package com.pocketquest.launcher.keyboard

import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TypistTest {
    /** A text field that notes the keys and actions it gets. With [mute] it doesn't say what is in it. */
    private inner class Box(start: String, private val mute: Boolean = false) :
        BaseInputConnection(View(ApplicationProvider.getApplicationContext()), true) {
        private val content = SpannableStringBuilder(start).also { Selection.setSelection(it, it.length) }
        val keys = mutableListOf<Int>()
        val actions = mutableListOf<Int>()
        val menu = mutableListOf<Int>()
        val text get() = content.toString()
        override fun getEditable(): Editable = content
        override fun getTextBeforeCursor(length: Int, flags: Int): CharSequence? = if (mute) null else super.getTextBeforeCursor(length, flags)
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) keys += event.keyCode
            return true
        }
        override fun performEditorAction(actionCode: Int): Boolean = actions.add(actionCode)
        override fun performContextMenuAction(id: Int): Boolean = menu.add(id)
        fun select(from: Int, to: Int) = Selection.setSelection(content, from, to)
    }

    private val prose = Field.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 0)
    private fun typist(box: InputConnection?) = Typist { box }
    private fun deleted(from: String) = Box(from).also { typist(it).delete(prose) }.text

    @Test fun `typing goes where the cursor is`() {
        val box = Box("ac")
        box.select(1, 1)
        typist(box).type("b")
        assertEquals("abc", box.text)
    }

    @Test fun `delete takes one whole character`() {
        assertEquals("a", deleted("ab"))
        assertEquals("a", deleted("a😀"))
        assertEquals("a", deleted("a👨‍👩‍👧‍👦"))
        assertEquals("a", deleted("a🇪🇬"))
        assertEquals("a", deleted("a👍🏽"))
        assertEquals("a", deleted("ae\u0301"))
    }

    @Test fun `harakat go before the letter they sit on`() {
        // Fatha and shadda on one letter, in the order they were typed.
        assertEquals("مر\u0651", deleted("مر\u0651\u064E"))
        assertEquals("مر", deleted("مر\u0651"))
        assertEquals("مَ", deleted("مَر"))
        // The key for lam-alef types two letters, and they go one at a time.
        assertEquals("ل", deleted("لا"))
    }

    @Test fun `delete takes the selection`() {
        val box = Box("one two")
        box.select(0, 4)
        typist(box).delete(prose)
        assertEquals("two", box.text)
        assertTrue(box.keys.isEmpty())
    }

    @Test fun `apps that won't tell get a real key`() {
        val mute = Box("abc", mute = true)
        typist(mute).delete(prose)
        assertEquals(listOf(KeyEvent.KEYCODE_DEL), mute.keys)
        val empty = Box("")
        typist(empty).delete(prose)
        assertEquals(listOf(KeyEvent.KEYCODE_DEL), empty.keys)
        val terminal = Box("abc")
        typist(terminal).delete(Field.of(InputType.TYPE_NULL, 0))
        assertEquals("abc" to listOf(KeyEvent.KEYCODE_DEL), terminal.text to terminal.keys)
    }

    private fun twoSpaces(after: String, field: Field = prose, apart: Long = 200, between: (Typist) -> Unit = {}): String {
        val box = Box(after)
        typist(box).run {
            space(field, 1_000)
            between(this)
            space(field, 1_000 + apart)
        }
        return box.text
    }

    @Test fun `two quick spaces after a word make a full stop`() {
        assertEquals("Hi. ", twoSpaces("Hi"))
        assertEquals("مرحبا. ", twoSpaces("مرحبا"))
        assertEquals("Hi  ", twoSpaces("Hi", apart = 2_000))
        assertEquals("Hi.  ", twoSpaces("Hi."))
        assertEquals("  ", twoSpaces(""))
        assertEquals("Hi  ", twoSpaces("Hi") { it.reset() })
    }

    @Test fun `and three make one, not two`() {
        val box = Box("Hi")
        typist(box).run { repeat(3) { space(prose, 1_000L + 100 * it) } }
        assertEquals("Hi.  ", box.text)
    }

    @Test fun `passwords and addresses keep both spaces`() {
        val password = Field.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 0)
        val web = Field.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI, 0)
        assertEquals("Hi  ", twoSpaces("Hi", password))
        assertEquals("Hi  ", twoSpaces("Hi", web))
    }

    @Test fun `Enter acts, breaks the line or is a key`() {
        val box = Box("a")
        typist(box).enter(Field.of(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH))
        assertEquals(listOf(EditorInfo.IME_ACTION_SEARCH), box.actions)
        typist(box).enter(Field.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 0))
        assertEquals("a\n", box.text)
        typist(box).enter(Field.of(InputType.TYPE_CLASS_TEXT, 0))
        assertEquals(listOf(KeyEvent.KEYCODE_ENTER), box.keys)
    }

    @Test fun `capitals start sentences`() {
        assertTrue(typist(Box("")).wantsCapital(prose))
        assertTrue(typist(Box("Hi. ")).wantsCapital(prose))
        assertFalse(typist(Box("Hi ")).wantsCapital(prose))
        assertFalse(typist(Box("")).wantsCapital(Field.of(InputType.TYPE_CLASS_TEXT, 0)))
    }

    @Test fun `paste is left to the app`() {
        val box = Box("a")
        typist(box).paste()
        assertEquals(listOf(android.R.id.paste), box.menu)
        assertEquals("a", box.text)
    }

    @Test fun `without a field nothing happens`() = typist(null).run {
        type("a"); space(prose, 1); delete(prose); enter(prose)
        assertFalse(wantsCapital(prose))
    }
}
