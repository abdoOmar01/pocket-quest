package com.pocketquest.launcher.keyboard

import android.icu.lang.UCharacter
import android.icu.lang.UProperty
import android.icu.util.VersionInfo
import com.pocketquest.launcher.model.KeyLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Checks the emoji against the tables of Unicode in Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmojiTest {
    private val all = EmojiGroup.entries.flatMap { it.emoji }
    private val keys get() = Emoji.sheets.flatMap { it.rows }.flatten()

    @Test fun `every emoji is there once`() {
        assertEquals(emptyList<String>(), all.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList())
        assertEquals(all, keys.map { it.label })
    }

    @Test fun `each is a single emoji that Android 8 can draw, as a picture`() {
        for (text in all) {
            val code = text.codePointAt(0)
            val rest = text.drop(Character.charCount(code))
            assertTrue(text, UCharacter.hasBinaryProperty(code, UProperty.EMOJI))
            assertTrue("$text is too new", UCharacter.getAge(code) <= VersionInfo.getInstance(10))
            assertEquals("$text needs U+FE0F, or has one too many", if (UCharacter.hasBinaryProperty(code, UProperty.EMOJI_PRESENTATION)) "" else "\uFE0F", rest)
        }
    }

    @Test fun `every sheet is full`() {
        for (sheet in Emoji.sheets) assertEquals("${sheet.group}", List(Emoji.ROWS) { Emoji.COLUMNS }, sheet.rows.map { it.size })
    }

    @Test fun `TalkBack has a name for each`() {
        keys.forEach { assertTrue(it.label, it.spoken.length > 1 && it.spoken[0].isUpperCase()) }
        assertEquals(keys.size, keys.map { it.spoken }.toSet().size)
        assertEquals("Grinning face", keys.first().spoken)
        assertEquals("Medium skin", KeyLayouts.nameOf("👍🏽"))
        assertNull(Emoji.toneOf("👍"))
    }

    @Test fun `hands come in five colors, and nothing else does`() {
        for (key in keys) {
            val takes = UCharacter.hasBinaryProperty(key.label.codePointAt(0), UProperty.EMOJI_MODIFIER_BASE)
            assertEquals(key.label, if (takes) 5 else 0, key.holds.size)
            key.holds.forEach { assertTrue(it.text, '\uFE0F' !in it.text) }
        }
    }

    @Test fun `delete takes a whole one`() {
        for (key in keys) for (text in listOf(key.label) + key.holds.map { it.text }) assertEquals(text, text.length, Typist.lastCharacter("a$text"))
    }

    @Test fun `the arrows go through all sheets and round`() {
        var state = KeyboardState().turnTo(Page.EMOJI)
        val seen = mutableListOf<Int>()
        repeat(Emoji.sheets.size) {
            seen += state.sheet
            state = state.turnTo(state.rows.last()[2].press as Press.Sheet)
        }
        assertEquals(Emoji.sheets.indices.toList(), seen)
        assertEquals(0, state.sheet)
        assertEquals(Press.Sheet(Emoji.sheets.lastIndex), state.rows.last()[1].press)
    }

    @Test fun `each group has a tab that opens its first sheet`() {
        assertEquals(EmojiGroup.entries.map { it.spoken }, KeyLayouts.tabs.map { it.spoken })
        assertEquals(EmojiGroup.entries.toList(), KeyLayouts.tabs.map { Emoji.sheets[(it.press as Press.Sheet).index].group })
    }

    @Test fun `every letter page and symbol page leads to the emoji`() {
        for (page in listOf(Page.LETTERS, Page.SYMBOLS, Page.MORE)) for (language in KeyLanguage.entries) {
            assertTrue(KeyLayouts.rows(page, language).last().any { it.press == Press.Turn(Page.EMOJI) })
        }
    }

    @Test fun `another field starts at the letters and the first sheet`() {
        val state = KeyboardState().turnTo(Page.EMOJI).turnTo(Press.Sheet(3))
        assertEquals(3, state.open(Field(), KeyLanguage.ENGLISH, again = true).sheet)
        val next = state.open(Field(), KeyLanguage.ENGLISH, again = false)
        assertEquals(Page.LETTERS to 0, next.page to next.sheet)
    }
}
