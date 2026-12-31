package com.radin.app

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.icu.util.Calendar
import android.icu.util.ULocale
import android.net.Uri
import android.provider.AlarmClock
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

    private val numberWords = mapOf(
        "صفر" to 0, "یک" to 1, "یه" to 1, "دو" to 2, "سه" to 3, "چهار" to 4,
        "پنج" to 5, "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9,
        "ده" to 10, "یازده" to 11, "دوازده" to 12, "سیزده" to 13,
        "چهارده" to 14, "پانزده" to 15, "پونزده" to 15, "شانزده" to 16,
        "هفده" to 17, "هجده" to 18, "نوزده" to 19, "بیست" to 20,
        "سی" to 30, "چهل" to 40, "پنجاه" to 50
    )

    // نام فارسی برنامه ← نام انگلیسی روی گوشی
    private val appAliases = mapOf(
        "تلگرام" to "telegram", "واتساپ" to "whatsapp", "واتس اپ" to "whatsapp",
        "اینستاگرام" to "instagram", "کروم" to "chrome", "یوتیوب" to "youtube",
        "نقشه" to "maps", "دوربین" to "camera", "تنظیمات" to "settings",
        "گالری" to "gallery", "ماشین حساب" to "calculator"
    )

    // معنی کدهای شیفت: اورژانس ۱۱۵ (محل صفر)
    private val emergencyCodes = mapOf(
        "DE" to "صبح و عصر",
        "N" to "شب",
        "D" to "صبح",
        "E" to "عصر",
        "EN" to "عصر و شب",
        "ND" to "شب و صبح",
        "S" to "مرخصی استعلاجی",
        "م" to "مرخصی استحقاقی"
    )

    // معنی کدهای شیفت: درمانگاه (محل یک)
    private val clinicCodes = mapOf(
        "ME" to "صبح و عصر",
        "M" to "صبح",
        "E" to "عصر",
        "N" to "شب",
        "EN" to "عصر و شب",
        "NM" to "شب و صبح",
        "H" to "مرخصی استحقاقی",
        "S" to "مرخصی استعلاجی"
    )

    fun handle(context: Context, raw: String): String {
        val text = normalize(raw)
        return try {
            when {
                NotesStore.isNoteCommand(text) -> NotesStore.handle(context, text, raw)
                MusicControl.isMusicCommand(text) -> MusicControl.handle(context, text)
                text.contains("شیفت") -> shiftAnswer(context, text)
                text.contains("چراغ قوه") || text.contains("فلش") ->
                    torch(context, !text.contains("خاموش"))
                text.contains("تایمر") -> timer(context, text)
                text.contains("زنگ بزن") || text.contains("تماس") ||
                    (text.contains("شماره") && text.contains("بگیر")) -> dial(context, text)
                text.contains("آلارم") || text.contains("الارم") ||
                    text.contains("بیدارم") || text.contains("زنگ") -> alarm(context, text)
                text.contains("باز کن") -> openApp(context, text)
                isTimeQuestion(text) -> timeAnswer()
                isDateQuestion(text) -> dateAnswer()
                text.contains("سلام") -> "سلام! من رادین هستم. چه کمکی از من برمی‌آید؟"
                else -> "این دستور را هنوز بلد نیستم: «$raw»"
            }
        } catch (e: Exception) {
            "نتوانستم این کار را انجام دهم: ${e.javaClass.simpleName}"
        }
    }

    // ---------- جواب به سؤال‌های شیفت ----------

    private fun cleanCode(code: String): String =
        code.trim().uppercase(Locale.US)
            .replace(".", "").replace(" ", "").replace("\u200c", "")

    // معنی کد شیفت به فارسی، بدون ساعت ورود و خروج
    private fun shiftWords(place: Int, code: String): String {
        val map = if (place == 0) emergencyCodes else clinicCodes
        return map[cleanCode(code)] ?: code
    }

    private fun isLeave(place: Int, code: String): Boolean =
        shiftWords(place, code).contains("مرخصی")

    private fun shiftAnswer(context: Context, text: String): String {
        val only = when {
            text.contains("درمانگاه") || text.contains("کلینیک") -> 1
            text.contains("115") || text.contains("اورژانس") -> 0
            else -> -1
        }
        val places = if (only >= 0) listOf(only) else listOf(0, 1)
        val names = listOf("۱۱۵", "درمانگاه")

        if (text.contains("بعدی")) {
            return places.joinToString(" | ") { p ->
                "شیفت بعدی " + names[p] + ": " + nextShift(context, p)
            }
        }

        if (text.contains("هفته")) {
            val c = ShiftStore.today()
            c.add(Calendar.DATE, -(c.get(Calendar.DAY_OF_WEEK) % 7))
            val counts = IntArray(2)
            for (i in 0..6) {
                val key = ShiftStore.key(c)
                for (p in 0..1) {
                    val s = ShiftStore.get(context, key, p)
                    if (s != null && !isLeave(p, s.first)) counts[p]++
                }
                c.add(Calendar.DATE, 1)
            }
            return "این هفته: " + places.joinToString("، ") { p ->
                names[p] + " " + toFa(counts[p].toString()) + " شیفت"
            }
        }

        val (offset, dayName) = when {
            text.contains("پس فردا") || text.contains("پسفردا") -> Pair(2, "پس‌فردا")
            text.contains("فردا") -> Pair(1, "فردا")
            text.contains("دیروز") -> Pair(-1, "دیروز")
            else -> Pair(0, "امروز")
        }
        val c = ShiftStore.today()
        c.add(Calendar.DATE, offset)
        val key = ShiftStore.key(c)
        val lines = places.map { p ->
            val s = ShiftStore.get(context, key, p)
            if (s == null) names[p] + ": شیفت نداری"
            else names[p] + ": " + shiftWords(p, s.first)
        }
        return dayName + " " + lines.joinToString(" | ")
    }

    // نزدیک‌ترین شیفت بعد از امروز (مرخصی شیفت حساب نمی‌شود)
    private fun nextShift(context: Context, place: Int): String {
        val c = ShiftStore.today()
        for (i in 1..60) {
            c.add(Calendar.DATE, 1)
            val s = ShiftStore.get(context, ShiftStore.key(c), place) ?: continue
            if (isLeave(place, s.first)) continue
            val day = when (i) {
                1 -> "فردا"
                2 -> "پس‌فردا"
                else -> ShiftStore.titleOf(c)
            }
            return day + "، " + shiftWords(place, s.first)
        }
        return "تا شصت روز آینده شیفتی ثبت نشده"
    }

    private fun torch(context: Context, on: Boolean): String {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "این گوشی چراغ‌قوه ندارد"
        manager.setTorchMode(id, on)
        return if (on) "چراغ‌قوه روشن شد" else "چراغ‌قوه خاموش شد"
    }

    // عددهای جمله (رقم یا حروف) را به رقم لاتین تبدیل می‌کند
    private fun tokens(text: String): List<String> {
        val words = text.replace(':', ' ').split(" ").filter { it.isNotBlank() }
            .map { numberWords[it]?.toString() ?: it }
        val out = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            val tens = words[i].toIntOrNull()
            val unit = words.getOrNull(i + 2)?.toIntOrNull()
            if (tens != null && tens >= 20 && tens % 10 == 0 &&
                words.getOrNull(i + 1) == "و" && unit != null && unit in 1..9
            ) {
                out.add((tens + unit).toString())
                i += 3
            } else {
                out.add(words[i])
                i++
            }
        }
        return out
    }

    private fun timer(context: Context, text: String): String {
        val t = tokens(text)
        var seconds = 0
        var lastUnit = 0
        for ((i, word) in t.withIndex()) {
            val unit = when {
                word.startsWith("ساعت") -> 3600
                word.startsWith("دقیقه") -> 60
                word.startsWith("ثانیه") -> 1
                else -> 0
            }
            if (unit > 0) {
                val before = t.getOrNull(i - 1)
                seconds += when (before) {
                    "نیم" -> unit / 2
                    "ربع" -> unit / 4
                    else -> (before?.toIntOrNull() ?: 0) * unit
                }
                lastUnit = unit
            } else if (word == "نیم" && t.getOrNull(i - 1) == "و") {
                seconds += lastUnit / 2
            }
        }
        if (seconds <= 0) return "مدت تایمر را بگو، مثلاً «تایمر پنج دقیقه»"
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        )
        return "تایمر تنظیم شد"
    }

    private fun alarm(context: Context, text: String): String {
        val t = tokens(text)
        val i = t.indexOfFirst { it.toIntOrNull() != null }
        if (i < 0) return "ساعت آلارم را بگو، مثلاً «آلارم ساعت هفت و نیم»"
        var hour = t[i].toInt()
        var next = i + 1
        if (t.getOrNull(next) == "و") next++
        val minute = when (t.getOrNull(next)) {
            "نیم" -> 30
            "ربع" -> 15
            else -> t.getOrNull(next)?.toIntOrNull() ?: 0
        }
        val evening = text.contains("شب") || text.contains("عصر") ||
            text.contains("بعد از ظهر") || text.contains("بعدازظهر")
        if (text.contains("شب") && hour == 12) hour = 0
        else if (evening && hour in 1..11 && !(text.contains("شب") && hour < 5)) hour += 12
        if (hour !in 0..23 || minute !in 0..59) return "ساعت را درست متوجه نشدم"
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        )
        val clock = String.format(Locale.US, "%02d:%02d", hour, minute)
        return "آلارم برای ساعت " + toFa(clock) + " تنظیم شد"
    }

    private fun dial(context: Context, text: String): String {
        val number = text.filter { it in '0'..'9' }
        if (number.length < 3) return ContactCaller.call(context, text)
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        return "شماره‌گیر باز شد: " + toFa(number)
    }

    private fun openApp(context: Context, text: String): String {
        val name = text.replace("باز کن", "").replace("برنامه", "").trim()
            .removeSuffix(" رو").removeSuffix(" را").trim()
        if (name.isEmpty()) return "کدام برنامه را باز کنم؟"
        val wanted = appAliases[name] ?: name
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
        val labels = apps.associateBy { normalize(it.loadLabel(pm).toString()).lowercase() }
        val match = labels[wanted] ?: labels[name]
            ?: labels.entries.firstOrNull { it.key.contains(wanted) || it.key.contains(name) }?.value
            ?: return "برنامه‌ی «$name» را پیدا نکردم"
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "این برنامه باز نمی‌شود"
        context.startActivity(launch)
        return "باز شد: $name"
    }

    private fun normalize(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            when (c) {
                'ي' -> sb.append('ی')
                'ك' -> sb.append('ک')
                '\u200c' -> sb.append(' ')
                in '۰'..'۹' -> sb.append('0' + (c - '۰'))
                in '٠'..'٩' -> sb.append('0' + (c - '٠'))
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
