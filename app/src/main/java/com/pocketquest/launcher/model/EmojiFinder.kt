package com.pocketquest.launcher.model

/**
 * Finds the emoji in a text, each as a whole: with its skin color, and joined ones such as families as one. Android 8
 * can't be asked which characters are emoji, so they are listed here.
 */
object EmojiFinder {
    /** Shown as pictures by themselves. */
    private const val PICTURES = "\\x{1F004}\\x{1F0CF}\\x{1F18E}\\x{1F191}-\\x{1F19A}\\x{1F201}\\x{1F21A}\\x{1F22F}\\x{1F232}-\\x{1F236}\\x{1F238}-\\x{1F23A}" +
        "\\x{1F250}\\x{1F251}\\x{1F300}-\\x{1F64F}\\x{1F680}-\\x{1F6FF}\\x{1F7E0}-\\x{1F7F0}\\x{1F90C}-\\x{1F9FF}\\x{1FA70}-\\x{1FAFF}" +
        "\\u231A\\u231B\\u23E9-\\u23EC\\u23F0\\u23F3\\u25FD\\u25FE\\u2614\\u2615\\u2648-\\u2653\\u267F\\u2693\\u26A1\\u26AA\\u26AB\\u26BD\\u26BE" +
        "\\u26C4\\u26C5\\u26CE\\u26D4\\u26EA\\u26F2\\u26F3\\u26F5\\u26FA\\u26FD\\u2705\\u270A\\u270B\\u2728\\u274C\\u274E\\u2753-\\u2755\\u2757" +
        "\\u2795-\\u2797\\u27B0\\u27BF\\u2B1B\\u2B1C\\u2B50\\u2B55"

    /** Plain signs, unless U+FE0F after them asks for the picture. */
    private const val SIGNS = "\\u00A9\\u00AE\\u203C\\u2049\\u2122\\u2139\\u2190-\\u21FF\\u2300-\\u27BF\\u2934\\u2935\\u2B00-\\u2BFF\\u3030\\u303D\\u3297\\u3299" +
        "\\x{1F170}-\\x{1F17F}\\x{1F202}\\x{1F237}"

    private const val TONE = "[\\x{1F3FB}-\\x{1F3FF}]"
    private const val FLAG_LETTER = "[\\x{1F1E6}-\\x{1F1FF}]"

    /** The hidden letters in the flags of England, Scotland and Wales. */
    private const val TAGS = "[\\x{E0020}-\\x{E007F}]"
    private const val ONE = "(?:[$PICTURES](?!\\uFE0E)|[$SIGNS](?=\\uFE0F|$TONE))\\uFE0F?$TONE?$TAGS*"
    private val emoji = Regex("$FLAG_LETTER$FLAG_LETTER|[0-9#*]\\uFE0F?\\u20E3|$ONE(?:\\u200D(?:$ONE|[\\u2640\\u2642\\u2695\\u2696\\u2708\\u2764]))*")

    fun find(text: String): List<IntRange> =
        // Most texts have none, and this is asked for every one.
        if (text.all { it < '\u00A9' && it != '\u20E3' }) emptyList() else emoji.findAll(text).map { it.range }.toList()

    /** The first [length] characters of [text], or a few less: none is cut in two. */
    fun cut(text: String, length: Int): String {
        if (length >= text.length) return text
        val inside = find(text).firstOrNull { length > it.first && length <= it.last }
        val end = inside?.first ?: length
        return text.substring(0, if (end > 0 && text[end - 1].isHighSurrogate()) end - 1 else end)
    }
}
