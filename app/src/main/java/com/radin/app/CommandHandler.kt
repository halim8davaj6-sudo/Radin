package com.radin.app

import android.icu.util.Calendar
import android.icu.util.ULocale
import java.util.Locale

object CommandHandler {

    private val months = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    // اندیس صفر = یکشنبه (مطابق DAY_OF_WEEK در Calendar)
    private val weekdays = arrayOf(
        "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه",
        "پنجشنبه", "جمعه", "شنبه"
    )

    fun handle(raw: String): String {
        val text = normalize(raw)
        return when {
            isTimeQuestion(text) -> timeAnswer()
            isDateQuestion(text) -> dateAnswer()
            text.contains("سلام") -> "سلام! من رادین هستم. چه کمکی از من برمی‌آید؟"
            else -> "این دستور را هنوز بلد نیستم: «$raw»"
        }
    }

    private fun normalize(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            when (c) {
                'ي' -> sb.append('ی')
                'ك' -> sb.append('ک')
                '\u200c' -> sb.append(' ')
                else -> sb.append(c)
            }
        }
        return sb.toString().trim()
    }

    private fun isTimeQuestion(t: String): Boolean =
        t.contains("ساعت") && (t.contains("چند") || t.contains("الان"))

    private fun isDateQuestion(t: String): Boolean =
        t.contains("تاریخ") || t.contains("چه روز") || t.contains("چندم")

    private fun timeAnswer(): String {
        val now = java.util.Calendar.getInstance()
        val h = now.get(java.util.Calendar.HOUR_OF_DAY)
        val m = now.get(java.util.Calendar.MINUTE)
        val clock = String.format(Locale.US, "%02d:%02d", h, m)
        return "الان ساعت " + toFa(clock) + " است"
    }

    private fun dateAnswer(): String {
        val cal = Calendar.getInstance(ULocale("fa_IR@calendar=persian"))
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return "امروز " + weekdays[dow - 1] + " " + toFa(day.toString()) +
            " " + months[month] + " " + toFa(year.toString()) + " است"
    }

    private fun toFa(s: String): String {
        val digits = "۰۱۲۳۴۵۶۷۸۹"
        val sb = StringBuilder()
        for (c in s) {
            if (c in '0'..'9') sb.append(digits[c - '0']) else sb.append(c)
        }
        return sb.toString()
    }
}
