package com.pocketquest.launcher.keyboard

import com.pocketquest.launcher.model.KeyLanguage
import com.pocketquest.launcher.ui.theme.Arabic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyLayoutsTest {
    private fun all(check: (Page, KeyLanguage, List<List<Key>>) -> Unit) {
        for (page in Page.entries) for (language in KeyLanguage.entries) check(page, language, KeyLayouts.rows(page, language))
    }

    private fun typed(page: Page, language: KeyLanguage) =
        KeyLayouts.rows(page, language).flatten().mapNotNull { (it.press as? Press.Type)?.text }

    @Test fun `every page has four rows, none wider than the others`() = all { page, language, rows ->
        assertEquals("$page $language", 4, rows.size)
        val wide = rows.maxOf { row -> row.sumOf { it.width.toDouble() } }
        // Only the home row of QWERTY is narrower, as on any keyboard.
        rows.forEach { row -> assertTrue("$page $language", wide - row.sumOf { it.width.toDouble() } <= 1.0) }
    }

    @Test fun `every page can delete, go on and get back to letters`() = all { page, language, rows ->
        val presses = rows.flatten().map { it.press }
        assertTrue("$page $language", Press.Delete in presses && Press.Enter in presses)
        if (page == Page.SYMBOLS || page == Page.MORE || page == Page.EMOJI) assertTrue(Press.Turn(Page.LETTERS) in presses)
        if (page.ordinal <= Page.MORE.ordinal) assertTrue(Press.Language in presses && Press.Space in presses)
    }

    @Test fun `no page has a key twice, and every key has a name`() = all { page, language, rows ->
        val texts = rows.flatten().mapNotNull { (it.press as? Press.Type)?.text }
        assertEquals("$page $language", texts.size, texts.toSet().size)
        rows.flatten().forEach { key ->
            assertTrue("$page $language $key", key.spoken.isNotBlank())
            assertEquals("$key", key.holds.size, key.holds.toSet().size)
        }
    }

    @Test fun `both alphabets are complete`() {
        assertEquals(('a'..'z').map { "$it" }, typed(Page.LETTERS, KeyLanguage.ENGLISH).filter { it[0].isLetter() }.sorted())
        val arabic = KeyLayouts.rows(Page.LETTERS, KeyLanguage.ARABIC).flatten()
        val reach = arabic.flatMap { key -> listOfNotNull(key.choice) + key.holds }.map { it.text }.toSet()
        for (c in "ابتثجحخدذرزسشصضطظعغفقكلمنهويىةءأإآؤئ") assertTrue("$c", "$c" in reach)
        // The letters themselves need no holding.
        for (c in "ابتثجحخدذرزسشصضطظعغفقكلمنهويىة") assertTrue("$c", "$c" in typed(Page.LETTERS, KeyLanguage.ARABIC))
        for (c in "\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652") assertTrue("$c" in reach)
    }

    @Test fun `every digit can be typed from letters and from symbols`() {
        for ((language, digits) in listOf(KeyLanguage.ENGLISH to "0123456789", KeyLanguage.ARABIC to "٠١٢٣٤٥٦٧٨٩0123456789")) {
            for (page in listOf(Page.LETTERS, Page.SYMBOLS)) {
                val reach = KeyLayouts.rows(page, language).flatten().flatMap { listOfNotNull(it.choice) + it.holds }.map { it.text }
                digits.forEach { assertTrue("$page $language $it", "$it" in reach) }
            }
        }
    }

    /** Press Start 2P's own signs beyond ASCII that the keys use, looked up in its table. */
    @Test fun `the pixel fonts can draw every key`() {
        val pixel = "àáâäãåāæçèéêëēìíîïīñòóôöõøōœßùúûüūýÿ€£¥¢•√π÷×§°©®™±≠≈…¡¿–—“”‘’«»" + (' '..'~').joinToString("")
        all { page, language, rows ->
            rows.flatten().filter { !it.emoji }.flatMap { key -> listOf(key.label) + key.holds.map { it.label } }.forEach { label ->
                assertTrue("$page $language $label", label.all { it in pixel || it in Arabic.DRAWN })
            }
        }
    }

    @Test fun `brackets type what they look like in Arabic`() {
        fun left(language: KeyLanguage) = KeyLayouts.rows(Page.SYMBOLS, language).flatten().first { it.label == "(" }.press
        assertEquals(Press.Type("("), left(KeyLanguage.ENGLISH))
        assertEquals(Press.Type(")"), left(KeyLanguage.ARABIC)) // drawn as ( there
    }

    @Test fun `a capital is a capital only where there is one`() {
        assertEquals(Choice("É"), Choice("é").raised())
        assertEquals(Choice("ß"), Choice("ß").raised())
        assertEquals(Choice("1"), Choice("1").raised())
    }

    @Test fun `email and web fields have their own sign beside the space bar`() {
        assertTrue(Press.Type("@") in KeyLayouts.rows(Page.LETTERS, KeyLanguage.ENGLISH, "@").last().map { it.press })
        assertTrue(Press.Type("/") in KeyLayouts.rows(Page.LETTERS, KeyLanguage.ARABIC, "/").last().map { it.press })
    }
}
