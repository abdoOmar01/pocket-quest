package com.pocketquest.launcher.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.pocketquest.launcher.model.KeyLanguage

/** What the Enter key does, as the text field asks for it. Without a [label] it is a new line. */
enum class Enter(val label: String?, val spoken: String) {
    LINE(null, "Enter"),
    GO("GO", "Go"),
    FIND("FIND", "Search"),
    SEND("SEND", "Send"),
    NEXT("NEXT", "Next field"),
    BACK("BACK", "Previous field"),
    DONE("DONE", "Done"),
}

/** The text field that is being typed in, as far as the keyboard cares. */
data class Field(
    val page: Page = Page.LETTERS,
    val enter: Enter = Enter.LINE,
    /** What to send the app for Enter; null for a new line. */
    val action: Int? = null,
    /** A password: what is typed is not shown big above the key. */
    val secret: Boolean = false,
    /** Ordinary sentences, where two spaces make a full stop. */
    val prose: Boolean = false,
    val manyLines: Boolean = false,
    /** Not a text field but something like a terminal or a game, which wants real keys. */
    val raw: Boolean = false,
    /** In place of the comma: @ for email addresses, / for web ones. */
    val corner: String? = null,
    /** Asks for Latin letters, whatever the language was. */
    val latin: Boolean = false,
    /** Which capitals it wants, as Android's flags. */
    val capitals: Int = 0,
) {
    companion object {
        /** Reads Android's description of a field. [customAction] is the id of an Enter label of the app's own. */
        fun of(inputType: Int, imeOptions: Int, customAction: Int? = null): Field {
            val kind = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            val text = kind == InputType.TYPE_CLASS_TEXT
            val email = text && (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
            val web = text && variation == InputType.TYPE_TEXT_VARIATION_URI
            val secret = if (text) {
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                kind == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
            val asked = when {
                imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0 -> Enter.LINE
                customAction != null -> Enter.DONE
                else -> when (imeOptions and EditorInfo.IME_MASK_ACTION) {
                    EditorInfo.IME_ACTION_GO -> Enter.GO
                    EditorInfo.IME_ACTION_SEARCH -> Enter.FIND
                    EditorInfo.IME_ACTION_SEND -> Enter.SEND
                    EditorInfo.IME_ACTION_NEXT -> Enter.NEXT
                    EditorInfo.IME_ACTION_PREVIOUS -> Enter.BACK
                    EditorInfo.IME_ACTION_DONE -> Enter.DONE
                    else -> Enter.LINE
                }
            }
            return Field(
                page = when (kind) {
                    InputType.TYPE_CLASS_NUMBER -> Page.NUMBERS
                    InputType.TYPE_CLASS_PHONE -> Page.PHONE
                    InputType.TYPE_CLASS_DATETIME -> Page.DATE
                    else -> Page.LETTERS
                },
                enter = asked,
                action = if (asked == Enter.LINE) null else customAction ?: (imeOptions and EditorInfo.IME_MASK_ACTION),
                secret = secret,
                prose = text && !secret && !email && !web,
                manyLines = text && inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0,
                raw = inputType == InputType.TYPE_NULL,
                corner = if (email) "@" else if (web) "/" else null,
                latin = email || imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII != 0,
                capitals = if (text && !secret && !email && !web) {
                    inputType and (InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
                } else {
                    0
                },
            )
        }
    }
}

/** Capitals: none, for the next letter, or until it is switched off. */
enum class Shift { OFF, ONCE, LOCK }

/** What the keyboard shows. It holds nothing of what is typed or copied. */
data class KeyboardState(
    val field: Field = Field(),
    val language: KeyLanguage = KeyLanguage.ENGLISH,
    val page: Page = field.page,
    val shift: Shift = Shift.OFF,
    /** The open one of [Emoji.sheets]. */
    val sheet: Int = 0,
    /** Something was copied, whatever it is. */
    val copied: Boolean = false,
    /** The player chose [shift]: automatic capitals wait until something is typed. */
    private val byHand: Boolean = false,
    /** When shift was last tapped, to tell a double tap; 0 for not lately. */
    private val shiftedAt: Long = 0,
) {
    val rows: List<List<Key>>
        get() = KeyLayouts.rows(page, language, this.field.corner, sheet)

    /** Terminals and games get real keys and know no pasting. */
    val pastes: Boolean get() = copied && !this.field.raw

    /** Letters come out as capitals. */
    val raised: Boolean get() = shift != Shift.OFF && page == Page.LETTERS && language == KeyLanguage.ENGLISH

    /** A field was opened, with the [saved] language. [again]: it is still the same one, so the page stays. */
    fun open(next: Field, saved: KeyLanguage, again: Boolean): KeyboardState =
        if (again && next.page == field.page) copy(field = next) else KeyboardState(next, if (next.latin) KeyLanguage.ENGLISH else saved, copied = copied)

    fun tapShift(now: Long): KeyboardState = when {
        shift == Shift.LOCK -> copy(shift = Shift.OFF, byHand = true, shiftedAt = 0)
        shiftedAt != 0L && now - shiftedAt <= DOUBLE_TAP_MILLIS -> copy(shift = Shift.LOCK, byHand = true, shiftedAt = 0)
        else -> copy(shift = if (shift == Shift.OFF) Shift.ONCE else Shift.OFF, byHand = true, shiftedAt = now)
    }

    /** Something was typed or deleted: a single capital is used up. */
    fun typed(): KeyboardState = copy(shift = if (shift == Shift.LOCK) Shift.LOCK else Shift.OFF, byHand = false, shiftedAt = 0)

    /** The text at the cursor asks for a capital, or doesn't. */
    fun auto(capital: Boolean): KeyboardState =
        if (byHand || shift == Shift.LOCK) this else copy(shift = if (capital) Shift.ONCE else Shift.OFF)

    fun turnTo(next: Page): KeyboardState = copy(page = next)

    fun turnTo(sheet: Press.Sheet): KeyboardState = copy(sheet = sheet.index)

    /** The next language, on its letters. */
    fun nextLanguage(): KeyboardState =
        copy(language = KeyLanguage.entries[(language.ordinal + 1) % KeyLanguage.entries.size], page = if (page == Page.LETTERS) page else Page.LETTERS)

    companion object {
        const val DOUBLE_TAP_MILLIS = 400L
    }
}
