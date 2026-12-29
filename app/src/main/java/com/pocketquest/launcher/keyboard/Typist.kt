package com.pocketquest.launcher.keyboard

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import java.text.BreakIterator

/**
 * Puts what is typed into the app that has the text field. It looks at the text beside the cursor only to
 * delete whole characters and to make a full stop of two spaces, and keeps none of it.
 */
class Typist(private val connection: () -> InputConnection?) {
    /** When the last space was typed, if nothing came after it. */
    private var spacedAt = 0L

    /** Another field: forget the last space. */
    fun reset() {
        spacedAt = 0
    }

    fun type(text: String) {
        spacedAt = 0
        connection()?.commitText(text, 1)
    }

    /** A space, or a full stop for the second of two quick ones after a word. */
    fun space(field: Field, now: Long) {
        val to = connection() ?: return
        val quick = spacedAt != 0L && now - spacedAt <= DOUBLE_SPACE_MILLIS
        if (quick && field.prose && endsWord(to.getTextBeforeCursor(2, 0)) && to.getSelectedText(0).isNullOrEmpty()) {
            to.beginBatchEdit()
            to.deleteSurroundingText(1, 0)
            to.commitText(". ", 1)
            to.endBatchEdit()
            spacedAt = 0
            return
        }
        to.commitText(" ", 1)
        spacedAt = now
    }

    private fun endsWord(before: CharSequence?): Boolean =
        before != null && before.length == 2 && before[1] == ' ' && (Character.isLetterOrDigit(before[0]) || before[0] in ")]\"'»”" || isMark(before[0]))

    /** The selection, or else the character before the cursor. */
    fun delete(field: Field) {
        spacedAt = 0
        val to = connection() ?: return
        if (field.raw) return key(to, KeyEvent.KEYCODE_DEL)
        if (!to.getSelectedText(0).isNullOrEmpty()) {
            to.commitText("", 1)
            return
        }
        val before = to.getTextBeforeCursor(LOOK_BACK, 0)
        // Nothing there, or an app that won't say: a real key lets it decide.
        if (before.isNullOrEmpty()) return key(to, KeyEvent.KEYCODE_DEL)
        to.deleteSurroundingText(lastCharacter(before.toString()), 0)
    }

    /** Has the app paste by itself, so that what was copied doesn't pass through here. */
    fun paste() {
        spacedAt = 0
        connection()?.performContextMenuAction(android.R.id.paste)
    }

    fun enter(field: Field) {
        spacedAt = 0
        val to = connection() ?: return
        when {
            field.action != null -> to.performEditorAction(field.action)
            field.manyLines -> to.commitText("\n", 1)
            else -> key(to, KeyEvent.KEYCODE_ENTER)
        }
    }

    /** Whether the next letter should be a capital. */
    fun wantsCapital(field: Field): Boolean = field.capitals != 0 && (connection()?.getCursorCapsMode(field.capitals) ?: 0) != 0

    private fun key(to: InputConnection, code: Int) {
        val now = SystemClock.uptimeMillis()
        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        to.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
        to.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags))
    }

    companion object {
        private const val DOUBLE_SPACE_MILLIS = 700L

        /** Long enough for the longest emoji, such as a family. */
        private const val LOOK_BACK = 64

        private fun isMark(c: Char) = c in '\u064B'..'\u0652' || c == '\u0670'

        /** How many chars the last visible character of [text] takes. Harakat go one by one, before their letter. */
        internal fun lastCharacter(text: String): Int {
            if (isMark(text.last())) return 1
            val characters = BreakIterator.getCharacterInstance().apply { setText(text) }
            val end = characters.last()
            return end - characters.previous().coerceAtLeast(0)
        }
    }
}
