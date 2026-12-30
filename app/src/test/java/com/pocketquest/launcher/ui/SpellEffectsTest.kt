package com.pocketquest.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pocketquest.launcher.model.Casting
import com.pocketquest.launcher.model.Spell
import com.pocketquest.launcher.ui.components.LocalStillFrame
import com.pocketquest.launcher.ui.menus.SPELL_STEPS
import com.pocketquest.launcher.ui.menus.SpellRow
import com.pocketquest.launcher.ui.theme.Retro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellEffectsTest : ScreenCase() {
    /** What is cast, and whether it goes on. */
    private val casts = listOf(Spell.LIGHT to true, Spell.LIGHT to false) + Spell.entries.drop(1).map { it to true }

    private fun picture(): IntArray {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        return IntArray(view.width * view.height).also { bitmap.getPixels(it, 0, view.width, 0, 0, view.width, view.height) }
    }

    @Test fun everySpellHasAnEffectOfItsOwn() {
        var step by mutableStateOf<Int?>(null)
        rule.setContent {
            Column(Modifier.background(Retro.MountainNear).fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                for ((spell, on) in casts) SpellRow(spell, torchOn = spell == Spell.LIGHT && on, step, on) {}
            }
        }
        val rows = casts.indices.map { i ->
            rowsOf(casts[i].first.title)[if (casts[i].second || casts[i].first != Spell.LIGHT) 0 else 1]
        }
        val rest = picture()
        snap("90-spells-rest")
        val width = rule.activity.window.decorView.width
        val changed = casts.map { mutableListOf<Set<Int>>() }
        for (next in 0 until SPELL_STEPS) {
            step = next
            val now = picture()
            snap("90-spells-$next")
            rows.forEachIndexed { i, (top, bottom) ->
                changed[i] += (top * width until bottom * width).filter { now[it] != rest[it] }.map { it - top * width }.toSet()
            }
        }
        changed.forEachIndexed { i, steps ->
            assertTrue("${casts[i]} always shows something: ${steps.map { it.size }}", steps.take(SPELL_STEPS - 1).all { it.isNotEmpty() })
            assertTrue("${casts[i]} moves", steps.toSet().size >= 6)
        }
        // No two alike at any moment.
        for (next in 0 until SPELL_STEPS - 1) assertEquals(casts.size, changed.map { it[next] }.toSet().size)
    }

    /** On a phone set to Arabic the picture is at the right, and its effect has to start there. */
    @Test fun effectsStartAtThePictureOnAMirroredScreenToo() {
        var step by mutableStateOf<Int?>(null)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Column(Modifier.background(Retro.MountainNear).fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                    for (spell in Spell.entries) SpellRow(spell, torchOn = false, step, on = true) {}
                }
            }
        }
        val width = rule.activity.window.decorView.width
        for (way in LayoutDirection.entries) {
            direction = way
            step = null
            val rest = picture()
            for (next in 0 until SPELL_STEPS) {
                step = next
                val now = picture()
                if (way == LayoutDirection.Rtl) snap("91-spells-mirrored-$next")
                if (next > 1) continue
                for (spell in Spell.entries) {
                    val (top, bottom) = rowsOf(spell.title).single()
                    val far = (top * width until bottom * width).filter { now[it] != rest[it] }.map { if (way == LayoutDirection.Ltr) it % width else width - 1 - it % width }
                    assertTrue("$spell $way ${far.min()}", far.min() < width / 5)
                    assertTrue("$spell $way ${far.max()}", far.max() < width * 3 / 5)
                }
            }
        }
    }

    /** Top and bottom of each row of the spell [name]. */
    private fun rowsOf(name: String): List<Pair<Int, Int>> =
        rule.onAllNodes(hasClickAction() and hasText(name)).fetchSemanticsNodes().map { it.boundsInRoot.top.toInt() to it.boundsInRoot.bottom.toInt() }

    @Test fun theEffectPlaysOnceAndLeavesNothingBehind() {
        rule.mainClock.autoAdvance = false
        var casting by mutableStateOf<Casting?>(null)
        rule.setContent {
            CompositionLocalProvider(LocalStillFrame provides false) {
                Column { for (spell in Spell.entries) SpellRow(spell, false, casting) {} }
            }
        }
        rule.mainClock.advanceTimeBy(100)
        val rest = picture()
        casting = Casting(Spell.SCRY, on = true, number = 1)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(150)
        assertTrue(!picture().contentEquals(rest))
        rule.mainClock.advanceTimeBy(Casting.MILLIS)
        assertTrue(picture().contentEquals(rest))
    }
}
