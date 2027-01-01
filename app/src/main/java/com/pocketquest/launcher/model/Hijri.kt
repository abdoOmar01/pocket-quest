package com.pocketquest.launcher.model

import java.time.DateTimeException
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** The date in the Hijri calendar, by Android's own Umm al-Qura tables, in Arabic. */
object Hijri {
    private val MONTHS = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

    /**
     * Like "١٤ رجب ١٤٤٨", or null for a day outside the tables. [offset] moves it by whole
     * days, for places where the month starts by sighting the moon. Without its [year] where room is short.
     */
    fun format(date: LocalDate, offset: Int = 0, year: Boolean = true): String? = try {
        val hijri = HijrahDate.from(date.plusDays(offset.toLong()))
        val month = MONTHS[hijri.get(ChronoField.MONTH_OF_YEAR) - 1]
        val day = "${digits(hijri.get(ChronoField.DAY_OF_MONTH))} $month"
        if (year) "$day ${digits(hijri.get(ChronoField.YEAR))}" else day
    } catch (e: DateTimeException) {
        null
    }

    private fun digits(number: Int): String = number.toString().map { '\u0660' + (it - '0') }.joinToString("")
}
