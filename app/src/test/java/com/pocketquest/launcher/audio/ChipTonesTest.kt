package com.pocketquest.launcher.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChipTonesTest {
    @Test fun `length matches the notes`() {
        val pcm = ChipTones.render(listOf(Note(440.0, 0.1), Note(880.0, 0.05)), sampleRate = 10_000)
        assertEquals(1_500, pcm.size)
    }

    @Test fun `every sound stays well inside 16-bit range`() {
        Sfx.entries.forEach { sfx ->
            val peak = ChipTones.render(sfx.notes).maxOf { abs(it.toInt()) }
            assertTrue("$sfx peak $peak", peak in 1..(Short.MAX_VALUE * 0.3).toInt())
        }
    }

    @Test fun `a rest is silent, and as long as it says`() {
        val pcm = ChipTones.render(listOf(Note(440.0, 0.01), Note(0.0, 0.02), Note(440.0, 0.01)), sampleRate = 10_000)
        assertEquals(400, pcm.size)
        assertTrue(pcm.slice(100 until 300).all { it == 0.toShort() })
        assertTrue(pcm[300] != 0.toShort())
    }

    @Test fun `every spell has a sound of its own, over soon`() {
        val spells = listOf(Sfx.LIGHT_ON, Sfx.LIGHT_OFF, Sfx.ALARM, Sfx.SNAP, Sfx.SCRY, Sfx.SUMMON)
        assertEquals(spells.size, spells.map { it.notes }.toSet().size)
        spells.forEach { sfx -> assertTrue("$sfx", sfx.notes.sumOf { it.seconds } <= 0.55) }
    }

    @Test fun `notes fade out so they do not click`() {
        val pcm = ChipTones.render(listOf(Note(440.0, 0.2)))
        val head = pcm.take(200).maxOf { abs(it.toInt()) }
        val tail = pcm.takeLast(200).maxOf { abs(it.toInt()) }
        assertTrue("tail $tail should be far quieter than head $head", tail * 20 < head)
    }

    @Test fun `square wave flips sign every half period`() {
        val pcm = ChipTones.render(listOf(Note(1000.0, 0.01)), sampleRate = 10_000)
        // Period of 10 samples: 5 high then 5 low.
        assertTrue(pcm.take(5).all { it > 0 })
        assertTrue(pcm.drop(5).take(5).all { it < 0 })
    }
}
