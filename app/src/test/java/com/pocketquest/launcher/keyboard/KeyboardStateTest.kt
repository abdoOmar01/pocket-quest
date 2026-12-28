package com.pocketquest.launcher.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.pocketquest.launcher.model.KeyLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardStateTest {
    private val text = InputType.TYPE_CLASS_TEXT
    private val state = KeyboardState()

    @Test fun `one tap on shift is for one letter, two quick ones stay`() {
        val once = state.tapShift(1_000)
        assertEquals(Shift.ONCE, once.shift)
        assertEquals(Shift.OFF, once.typed().shift)
        val lock = once.tapShift(1_300)
        assertEquals(Shift.LOCK, lock.shift)
        assertEquals(Shift.LOCK, lock.typed().auto(false).shift)
        assertEquals(Shift.OFF, lock.tapShift(1_500).shift)
        // Two slow taps are on and off again.
        assertEquals(Shift.OFF, once.tapShift(2_000).shift)
    }

    @Test fun `two quick taps lock it also when the capital came by itself`() {
        val auto = state.auto(true)
        assertEquals(Shift.ONCE, auto.shift)
        assertEquals(Shift.OFF, auto.tapShift(1_000).shift)
        assertEquals(Shift.LOCK, auto.tapShift(1_000).tapShift(1_200).shift)
    }

    @Test fun `automatic capitals never undo a choice, until something is typed`() {
        assertEquals(Shift.ONCE, state.tapShift(1_000).auto(false).shift)
        assertEquals(Shift.OFF, state.auto(true).tapShift(1_000).auto(true).shift)
        assertEquals(Shift.ONCE, state.auto(true).tapShift(1_000).typed().auto(true).shift)
    }

    @Test fun `only English letters are raised`() {
        val on = state.tapShift(1)
        assertTrue(on.raised)
        assertFalse(on.turnTo(Page.SYMBOLS).raised)
        assertFalse(on.nextLanguage().raised)
    }

    @Test fun `the language key goes round and comes back to the letters`() {
        val arabic = state.turnTo(Page.SYMBOLS).nextLanguage()
        assertEquals(KeyLanguage.ARABIC to Page.LETTERS, arabic.language to arabic.page)
        assertEquals(KeyLanguage.ENGLISH, arabic.nextLanguage().language)
    }

    @Test fun `each kind of field gets its page`() {
        fun page(type: Int) = Field.of(type, 0).page
        assertEquals(Page.LETTERS, page(text))
        assertEquals(Page.NUMBERS, page(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL))
        assertEquals(Page.PHONE, page(InputType.TYPE_CLASS_PHONE))
        assertEquals(Page.DATE, page(InputType.TYPE_CLASS_DATETIME))
        assertEquals(Page.LETTERS, page(InputType.TYPE_NULL))
        assertTrue(Field.of(InputType.TYPE_NULL, 0).raw)
    }

    @Test fun `Enter does what the field asks`() {
        fun enter(options: Int, custom: Int? = null) = Field.of(text, options, custom).let { it.enter to it.action }
        assertEquals(Enter.FIND to EditorInfo.IME_ACTION_SEARCH, enter(EditorInfo.IME_ACTION_SEARCH))
        assertEquals(Enter.SEND to EditorInfo.IME_ACTION_SEND, enter(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_FULLSCREEN))
        assertEquals(Enter.LINE to null, enter(EditorInfo.IME_ACTION_UNSPECIFIED))
        assertEquals(Enter.LINE to null, enter(EditorInfo.IME_ACTION_NONE))
        // Chats: Enter is a new line, though the field has an action.
        assertEquals(Enter.LINE to null, enter(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_ENTER_ACTION))
        assertEquals(Enter.DONE to 77, enter(EditorInfo.IME_ACTION_UNSPECIFIED, custom = 77))
    }

    @Test fun `passwords are secret and get no help`() {
        val sentences = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) {
            val field = Field.of(text or variation or sentences, 0)
            assertTrue(field.secret)
            assertFalse(field.prose)
            assertEquals(0, field.capitals)
        }
        assertTrue(Field.of(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD, 0).secret)
        val chat = Field.of(text or sentences or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE, 0)
        assertTrue(chat.prose && !chat.secret)
        assertEquals(sentences, chat.capitals)
        // The same bits mean something else in a field for numbers.
        assertFalse(Field.of(InputType.TYPE_CLASS_PHONE or 0x10, 0).secret)
    }

    @Test fun `email starts in English and forgets that afterwards`() {
        val email = Field.of(text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 0)
        assertEquals("@", email.corner)
        assertEquals(KeyLanguage.ENGLISH, state.open(email, KeyLanguage.ARABIC, again = false).language)
        assertEquals(KeyLanguage.ARABIC, state.open(Field.of(text, 0), KeyLanguage.ARABIC, again = false).language)
        assertNull(Field.of(text, 0).corner)
    }

    @Test fun `a field that starts again keeps the page`() {
        val symbols = state.turnTo(Page.SYMBOLS)
        assertEquals(Page.SYMBOLS, symbols.open(Field.of(text, 0), KeyLanguage.ENGLISH, again = true).page)
        assertEquals(Page.LETTERS, symbols.open(Field.of(text, 0), KeyLanguage.ENGLISH, again = false).page)
        assertEquals(Page.PHONE, symbols.open(Field.of(InputType.TYPE_CLASS_PHONE, 0), KeyLanguage.ENGLISH, again = true).page)
    }
}
