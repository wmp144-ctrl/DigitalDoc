package com.digitaldoc.manager.util

import android.content.Context
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.text.SimpleDateFormat

object Formats {
    private const val DAY_MS = 86_400_000L
    private val PERSIAN_MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun isPersian(context: Context): Boolean {
        val locales = context.resources.configuration.locales
        return locales.size() > 0 && locales[0].language == "fa"
    }

    fun digits(value: String, isFa: Boolean): String {
        if (!isFa) return value
        return buildString {
            value.forEach { ch ->
                append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch)
            }
        }
    }

    fun number(value: Long, isFa: Boolean): String =
        digits(String.format(Locale.US, "%,d", value), isFa)

    fun size(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    fun date(millis: Long?, isFa: Boolean): String =
        formatDate(millis, isFa, TimeZone.getDefault())

    /** Date-only values such as expiry dates are stored as UTC midnight. */
    fun dateOnly(millis: Long?, isFa: Boolean): String =
        formatDate(millis, isFa, TimeZone.getTimeZone("UTC"))

    fun dateTime(millis: Long?, isFa: Boolean): String {
        if (millis == null) return ""
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))
        return if (isFa) {
            digits(time, true) + "، " + formatDate(millis, true, TimeZone.getDefault())
        } else {
            formatDate(millis, false, TimeZone.getDefault()) + " · " + time
        }
    }

    private fun formatDate(millis: Long?, isFa: Boolean, zone: TimeZone): String {
        if (millis == null) return ""
        if (isFa) {
            val cal = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = millis }
            val (jy, jm, jd) = gregorianToJalali(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            return digits("$jd ${PERSIAN_MONTHS[jm - 1]} $jy", true)
        }
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US).apply { timeZone = zone }
        return formatter.format(Date(millis))
    }

    fun shortDateForName(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d%02d%02d-%02d%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    fun todayStartUtc(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
        return utc.timeInMillis
    }

    fun daysUntil(expiryUtc: Long): Int =
        Math.floorDiv(expiryUtc - todayStartUtc(), DAY_MS).toInt()

    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val daysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var jy = if (gy <= 1600) 0 else 979
        val gy2 = if (gy > 1600) gy - 1600 else gy - 621
        var days = 365 * gy2 + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 - 80 +
            gd + daysInMonth[gm - 1]
        if (gm > 2 && ((gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0)) days++
        jy += 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return Triple(jy, jm, jd)
    }
}
