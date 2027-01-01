package com.pocketquest.launcher.model

import java.text.Normalizer
import java.util.Locale

/**
 * FIND ITEM matching. Best matches come first: the name starts with the query, then a later
 * word does, then the query is the words' initials ("gm" finds "Google Maps"), then the name
 * merely contains it. Case and accents are ignored, and so are the differences in Arabic that people
 * leave out as they type. Equal matches keep the bag's A–Z order.
 */
object Search {
    private const val PREFIX = 0
    private const val WORD = 1
    private const val INITIALS = 2
    private const val CONTAINS = 3

    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** "The", which is one word with what follows it. */
    private const val ARTICLE = "ال"

    fun rank(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = normalize(query)
        if (q.isEmpty()) return apps
        return apps
            .mapNotNull { app -> score(normalize(app.label), q)?.let { app to it } }
            .sortedBy { it.second } // stable: ties stay in A–Z order
            .map { it.first }
    }

    /** How well [label] matches [query], both already [normalize]d; lower is better, null is no match. */
    fun score(label: String, query: String): Int? {
        if (query.isEmpty()) return CONTAINS
        if (startsWord(label, query)) return PREFIX
        val words = label.split(separators).filter { it.isNotEmpty() }
        if (words.drop(1).any { startsWord(it, query) }) return WORD
        if (query.length >= 2 && words.size >= 2 && words.joinToString("") { it.take(1) }.startsWith(query)) return INITIALS
        if (label.contains(query)) return CONTAINS
        // "whatsapp" still finds "Whats App", and "w app" finds "WhatsApp".
        val bareQuery = query.replace(separators, "")
        if (bareQuery.isNotEmpty() && label.replace(separators, "").contains(bareQuery)) return CONTAINS
        return null
    }

    /** "قرآن" also starts "القرآن". */
    private fun startsWord(word: String, query: String) =
        word.startsWith(query) || (word.length > ARTICLE.length && word.startsWith(ARTICLE) && word.startsWith(query, ARTICLE.length))

    fun normalize(text: String): String =
        // This also takes the hamza and the madda off their letters.
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").replace("ـ", "").map(::plain).joinToString("").lowercase(Locale.ROOT).trim()

    /** One letter for those that are typed for each other, and 0 to 9 for Arabic digits. */
    private fun plain(c: Char): Char = when (c) {
        'ى' -> 'ي'
        'ة' -> 'ه'
        'ٱ' -> 'ا'
        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
        else -> c
    }
}
