package com.pocketquest.launcher.pixel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpritesTest {
    private val all = Sprites::class.java.declaredMethods
        .filter { it.returnType == Sprite::class.java && it.parameterCount == 0 }
        .associate { it.name to it.invoke(Sprites) as Sprite }

    /** A row that is too long, or one too many, would be cut off without a word. */
    @Test fun `every sprite fits its grid and is all drawn`() {
        assertTrue(all.size >= 20)
        for ((name, sprite) in all) {
            assertTrue("$name: ${sprite.rows.size} rows", sprite.rows.size <= sprite.height)
            for (row in sprite.rows) assertTrue("$name: $row", row.length <= sprite.width)
            val drawn = sprite.rows.sumOf { row -> row.count { it != '.' } }
            assertEquals("$name has a letter without a color", drawn, sprite.pixels.count { it != 0 })
        }
    }

    @Test fun `spells are on the grid of the app icons`() {
        for (spell in listOf(Sprites.light, Sprites.lightOn, Sprites.alarm, Sprites.camera, Sprites.orb, Sprites.phone, Sprites.handset)) {
            assertEquals(20 to 20, spell.width to spell.height)
        }
    }
}
