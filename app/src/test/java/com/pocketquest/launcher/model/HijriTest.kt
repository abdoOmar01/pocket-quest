package com.pocketquest.launcher.model

import com.pocketquest.launcher.ui.theme.Arabic
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HijriTest {
    @Test fun `days have their Umm al-Qura date`() {
        assertEquals("١٤ رجب ١٤٤٨", Hijri.format(LocalDate.of(2026, 12, 23)))
        // Official starts of Ramadan and of the new year in Saudi Arabia.
        assertEquals("١ رمضان ١٤٤٥", Hijri.format(LocalDate.of(2024, 3, 11)))
        assertEquals("١ محرم ١٤٤٦", Hijri.format(LocalDate.of(2024, 7, 7)))
    }

    @Test fun `the offset moves it by days, over the end of a month or year too`() {
        assertEquals("١٢ رجب ١٤٤٨", Hijri.format(LocalDate.of(2026, 12, 23), -2))
        assertEquals("٢٩ شعبان ١٤٤٥", Hijri.format(LocalDate.of(2024, 3, 11), -1))
        assertEquals("١ محرم ١٤٤٦", Hijri.format(LocalDate.of(2024, 7, 6), 1))
    }

    @Test fun `every month has a name of its own, in letters the pixel font has`() {
        val year = (0L until 354).mapNotNull { Hijri.format(LocalDate.of(2025, 6, 26).plusDays(it)) }
        assertEquals(12, year.map { it.substringAfter(' ') }.distinct().size)
        for (day in year) assertEquals(day, listOf(day.indices), Arabic.runs(day))
    }

    @Test fun `it can go without the year`() {
        assertEquals("١٤ رجب", Hijri.format(LocalDate.of(2026, 12, 23), year = false))
        assertEquals("١ رمضان", Hijri.format(LocalDate.of(2024, 3, 10), 1, year = false))
    }

    @Test fun `days outside the tables have none`() {
        assertNull(Hijri.format(LocalDate.of(1800, 1, 1)))
        assertNull(Hijri.format(LocalDate.of(2300, 1, 1)))
    }
}
