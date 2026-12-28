package com.pocketquest.launcher.keyboard

import com.pocketquest.launcher.model.KeyLanguage

/** What a key does. */
sealed interface Press {
    /** Types [text]. */
    data class Type(val text: String) : Press
    data object Space : Press
    data object Shift : Press
    data object Delete : Press
    data object Enter : Press

    /** To the next language. Holding it opens Android's list of keyboards. */
    data object Language : Press
    data class Turn(val page: Page) : Press
}

/** The faces of the keyboard. The last three are number pads. */
enum class Page { LETTERS, SYMBOLS, MORE, NUMBERS, PHONE, DATE }

/** Something a key can type: [text], shown as [label]. Harakat need something to sit on, so theirs differ. */
data class Choice(val text: String, val label: String = text) {
    /** As a capital, where it has one that is as long: ß has none. */
    fun raised(): Choice = Choice(raise(text), raise(label))

    private fun raise(s: String) = s.uppercase().takeIf { it.length == s.length } ?: s
}

/**
 * A key, [width] columns wide. [holds] is what holding it offers, the likeliest first. [spoken] is what
 * TalkBack says when [label] is no word or letter.
 */
data class Key(
    val press: Press,
    val label: String = "",
    val holds: List<Choice> = emptyList(),
    val width: Float = 1f,
    val spoken: String = label,
) {
    /** What it types with one tap, if it is a key for typing. */
    val choice: Choice? get() = (press as? Press.Type)?.let { Choice(it.text, label) }
}

/** Where every key is, from left to right. Plain data, so that tests can go through all of it. */
object KeyLayouts {
    /** TalkBack is silent about most signs on their own. First here, as the keys below look themselves up in it. */
    private val names = mapOf(
        "," to "Comma", "." to "Full stop", "،" to "Arabic comma", "؛" to "Arabic semicolon", "؟" to "Arabic question mark",
        ";" to "Semicolon", ":" to "Colon", "!" to "Exclamation mark", "?" to "Question mark", "'" to "Apostrophe", "\"" to "Quotation mark",
        "@" to "At", "#" to "Hash", "$" to "Dollar", "%" to "Percent", "&" to "And", "-" to "Hyphen", "+" to "Plus", "/" to "Slash",
        "(" to "Left parenthesis", ")" to "Right parenthesis", "[" to "Left bracket", "]" to "Right bracket",
        "{" to "Left brace", "}" to "Right brace", "<" to "Less than", ">" to "Greater than", "*" to "Star", "~" to "Tilde",
        "`" to "Backtick", "|" to "Vertical bar", "•" to "Bullet", "√" to "Square root", "π" to "Pi", "÷" to "Divided by", "×" to "Times",
        "§" to "Section", "°" to "Degrees", "£" to "Pound", "¢" to "Cent", "€" to "Euro", "¥" to "Yen", "^" to "Caret", "=" to "Equals",
        "…" to "Ellipsis", "\\" to "Backslash", "_" to "Underscore", "©" to "Copyright", "±" to "Plus or minus", "ـ" to "Tatweel",
        "\u064E" to "Fatha", "\u064F" to "Damma", "\u0650" to "Kasra", "\u0652" to "Sukun", "\u0651" to "Shadda",
        "\u064B" to "Fathatan", "\u064C" to "Dammatan", "\u064D" to "Kasratan",
        "–" to "Dash", "—" to "Long dash", "“" to "Opening quote", "”" to "Closing quote", "«" to "Opening guillemet", "»" to "Closing guillemet",
        "‘" to "Opening single quote", "’" to "Closing single quote", "٪" to "Arabic percent",
    )

    /** The keys of [page]. [corner] is what a web or email field has in place of the comma. */
    fun rows(page: Page, language: KeyLanguage, corner: String? = null): List<List<Key>> {
        val arabic = language == KeyLanguage.ARABIC
        return when (page) {
            Page.LETTERS -> (if (arabic) arabicLetters else englishLetters) + listOf(bottom(Page.SYMBOLS, arabic, corner, if (arabic) 5f else 4f))
            Page.SYMBOLS -> symbols(arabic) + listOf(bottom(Page.LETTERS, arabic, corner, 4f))
            Page.MORE -> more(arabic) + listOf(bottom(Page.LETTERS, arabic, corner, 4f))
            Page.NUMBERS -> pad("-", "+", ".", ",")
            Page.PHONE -> pad("+", null, "*", "#")
            Page.DATE -> pad("/", ":", ".", "-")
        }
    }

    private fun type(text: String, vararg holds: String, label: String = text, width: Float = 1f) =
        Key(Press.Type(text), label, holds.map { Choice(it) }, width, names[label] ?: label)

    /** "a:àá" is a key for a that offers à and á. */
    private fun letters(row: String) = row.split(' ').map { k -> type(k.substringBefore(':'), *k.substringAfter(':', "").map(Char::toString).toTypedArray()) }

    private val shift = Key(Press.Shift, width = 1.5f, spoken = "Shift")
    private fun delete(width: Float) = Key(Press.Delete, width = width, spoken = "Delete")
    private fun enter(width: Float) = Key(Press.Enter, width = width, spoken = "Enter")

    // Digits first where a key has one: they are what people hold for most.
    private val englishLetters = listOf(
        letters("q:1 w:2 e:3éèêëē r:4 t:5 y:6ýÿ u:7úùûüū i:8íìîïī o:9óòôöõøōœ p:0"),
        letters("a:áàâäãåāæ s:ß d f g h j k l"),
        listOf(shift) + letters("z x c:ç v b n:ñ m") + delete(1.5f),
    )

    private val arabicLetters = listOf(
        letters("ض:١1 ص:٢2 ث:٣3 ق:٤4 ف:٥5 غ:٦6 ع:٧7 ه:٨8 خ:٩9 ح:٠0 ج:چ"),
        letters("ش س ي:ئى ب:پ ل ا:أإآءٱ ت:ة ن م ك:گ ط"),
        letters("ذ ء:أإؤئ ر") + type("لا", "لأ", "لإ", "لآ") + letters("ى:ئ ة:ه و:ؤ ز:ژ ظ د") + delete(1f),
    )

    private val harakat = "\u064E\u064F\u0650\u0652\u0651\u064B\u064C\u064D".map { Choice("$it", "ـ$it") }

    private fun bottom(turn: Page, arabic: Boolean, corner: String?, space: Float): List<Key> = listOf(
        Key(
            Press.Turn(turn),
            label = if (turn == Page.SYMBOLS) "?123" else if (arabic) "ابج" else "ABC",
            width = 1.5f,
            spoken = if (turn == Page.SYMBOLS) "Numbers and symbols" else "Letters",
        ),
        Key(Press.Language, spoken = if (arabic) "Switch to English" else "Switch to Arabic"),
        when {
            corner != null -> type(corner, ",", ":", "-", "_")
            arabic -> type("،", "؛", "؟", "!", ":")
            else -> type(",", ";", ":", "!", "?")
        },
        Key(Press.Space, width = space, spoken = "Space"),
        if (arabic) type(".").copy(holds = harakat + listOf(Choice("ـ"), Choice("؟"))) else type(".", "?", "!", "'", "\"", "-"),
        enter(1.5f),
    )

    private fun symbols(arabic: Boolean) = listOf(
        if (arabic) letters("١:1 ٢:2 ٣:3 ٤:4 ٥:5 ٦:6 ٧:7 ٨:8 ٩:9 ٠:0") else letters("1 2 3 4 5 6 7 8 9 0"),
        letters("@ # $:€£¥¢") + type("%", *(if (arabic) arrayOf("٪") else emptyArray())) + letters("& -:–—_ +:±") + brackets("()", arabic) + letters("/"),
        listOf(Key(Press.Turn(Page.MORE), "=\\<", width = 1.5f, spoken = "More symbols")) +
            letters("*:•°") + type("\"", "“", "”", "«", "»") + type("'", "‘", "’") + type(":") +
            (if (arabic) letters("؛ ! ؟") else letters("; !:¡ ?:¿")) + delete(1.5f),
    )

    private fun more(arabic: Boolean) = listOf(
        letters("~ ` | • √ π ÷ × § °"),
        letters("£ ¢ € ¥ ^ =:≠≈ …") + brackets("{}", arabic) + type("\\"),
        listOf(Key(Press.Turn(Page.SYMBOLS), "?123", width = 1.5f, spoken = "Numbers and symbols")) +
            letters("_ ©:®™") + brackets("[]", arabic) + brackets("<>", arabic) + type(if (arabic) "ـ" else "±") + delete(1.5f),
    )

    /**
     * Text turns brackets around when it is read from the right: what opens is stored as ( and looks like ).
     * So that a key types what it shows, it stores the other one there.
     */
    private fun brackets(pair: String, arabic: Boolean): List<Key> {
        val (left, right) = pair.map(Char::toString)
        return listOf(type(if (arabic) right else left, label = left), type(if (arabic) left else right, label = right))
    }

    /** [side] and [under] are to the right of 6 and 9 (nothing in [under] makes it a space), [left] and [right] beside 0. */
    private fun pad(side: String, under: String?, left: String, right: String) = listOf(
        letters("1 2 3") + delete(1f),
        letters("4 5 6") + type(side),
        letters("7 8 9") + (if (under != null) type(under) else Key(Press.Space, spoken = "Space")),
        listOf(type(left), type("0"), type(right), enter(1f)),
    )

    /** What TalkBack says for [text]. */
    fun nameOf(text: String): String = names[text] ?: text
}
