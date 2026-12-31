package com.radin.app

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private fun toFaDigits(s: String): String {
    val digits = "۰۱۲۳۴۵۶۷۸۹"
    val sb = StringBuilder()
    for (c in s) {
        if (c in '0'..'9') sb.append(digits[c - '0']) else sb.append(c)
    }
    return sb.toString()
}

// ---------------- کنترل موسیقی و صدا ----------------

object MusicControl {

    private const val MI_MUSIC = "com.miui.player"
    private const val SPOTIFY = "com.spotify.music"
    private const val BEEP = "com.beep.tunes"

    private val stopWords = setOf(
        "آهنگ", "موزیک", "موسیقی", "پخش", "کن", "را", "رو", "لطفا", "لطفاً",
        "بزن", "بذار", "بزار", "بگذار", "از", "برام", "برایم", "یه", "یک",
        "آهنگی", "پلی", "پیدا", "آنلاین", "اینترنت", "اینترنتی", "گوگل",
        "اسپاتیفای", "یوتیوب", "بیپ", "تونز", "بیپتونز", "ذخیره", "دانلود", "و"
    )

    private val onlineWords = listOf("پیدا", "آنلاین", "اینترنت", "گوگل")

    fun isMusicCommand(t: String): Boolean {
        if (t.contains("آهنگ") || t.contains("موزیک") || t.contains("موسیقی") ||
            t.contains("پخش")
        ) return true
        if (t.contains("صدا") || t.contains("ولوم")) return true
        if (t.contains("بلندتر") || t.contains("بلند تر") || t.contains("کمتر") ||
            t.contains("کم تر") || t.contains("آهسته") || t.contains("سکوت")
        ) return true
        val short = t.split(" ").filter { it.isNotBlank() }.size <= 2
        return short && (t.contains("بعدی") || t.contains("قبلی") || t.contains("توقف") ||
            t.contains("مکث") || t.contains("ایست"))
    }

    fun handle(context: Context, t: String): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

        fun percent(): String {
            val now = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            return toFaDigits((now * 100 / max).toString()) + " درصد"
        }

        val digits = t.filter { it in '0'..'9' }
        return when {
            t.contains("بی صدا") || t.contains("بیصدا") || t.contains("سکوت") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "صدا قطع شد"
            }
            t.contains("صدا دار") || t.contains("رفع سکوت") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                "صدا وصل شد"
            }
            digits.isNotEmpty() && (t.contains("صدا") || t.contains("ولوم")) -> {
                val p = digits.toInt().coerceIn(0, 100)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, p * max / 100, AudioManager.FLAG_SHOW_UI)
                "صدا روی " + toFaDigits(p.toString()) + " درصد تنظیم شد"
            }
            t.contains("بلندتر") || t.contains("بلند تر") || t.contains("بلند کن") ||
                t.contains("زیاد") || t.contains("بالاتر") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "صدا زیاد شد: " + percent()
            }
            t.contains("کمتر") || t.contains("کم تر") || t.contains("کم کن") ||
                t.contains("آهسته") || t.contains("پایین") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "صدا کم شد: " + percent()
            }
            t.contains("بعدی") -> {
                key(am, KeyEvent.KEYCODE_MEDIA_NEXT)
                "آهنگ بعدی"
            }
            t.contains("قبلی") -> {
                key(am, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                "آهنگ قبلی"
            }
            t.contains("توقف") || t.contains("متوقف") || t.contains("مکث") ||
                t.contains("ایست") || t.contains("وایسا") || t.contains("بس کن") -> {
                key(am, KeyEvent.KEYCODE_MEDIA_PAUSE)
                "پخش متوقف شد"
            }
            else -> play(context, am, t)
        }
    }

    private fun isInstalled(context: Context, pkg: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(pkg) != null

    private fun searchIn(context: Context, pkg: String, name: String): Boolean {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, name)
            setPackage(pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    private fun youtube(context: Context, name: String): String {
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(name))
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(web)
        return "«$name» را در یوتیوب جستجو کردم، آهنگ را از نتایج انتخاب کن"
    }

    private fun play(context: Context, am: AudioManager, t: String): String {
        val name = t.split(" ").filter { it.isNotBlank() && it !in stopWords }
            .joinToString(" ").trim()
        val note = if (t.contains("ذخیره") || t.contains("دانلود"))
            "ذخیره‌ی آهنگ را انجام نمی‌دهم. " else ""

        val wantsSpotify = t.contains("اسپاتیفای")
        val wantsYoutube = t.contains("یوتیوب")
        val wantsBeep = t.contains("بیپ تونز") || t.contains("بیپتونز")
        val wantsOnline = wantsSpotify || wantsYoutube || wantsBeep ||
            onlineWords.any { t.contains(it) }

        if (name.isEmpty()) {
            val launch = context.packageManager.getLaunchIntentForPackage(MI_MUSIC)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                Handler(Looper.getMainLooper()).postDelayed({
                    key(am, KeyEvent.KEYCODE_MEDIA_PLAY)
                }, 1500)
                return note + "برنامه‌ی موسیقی باز شد، پخش شروع می‌شود"
            }
            key(am, KeyEvent.KEYCODE_MEDIA_PLAY)
            return note + "پخش شروع شد"
        }

        if (wantsOnline) {
            if (wantsYoutube) return note + youtube(context, name)
            val pkg = when {
                wantsBeep -> BEEP
                wantsSpotify -> SPOTIFY
                isInstalled(context, SPOTIFY) -> SPOTIFY
                else -> null
            }
            if (pkg == null) return note + youtube(context, name)
            if (searchIn(context, pkg, name)) {
                return note + "دارم «$name» را آنلاین پخش می‌کنم"
            }
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return note + "برنامه باز شد، «$name» را داخلش جستجو کن"
            }
            return note + youtube(context, name)
        }

        if (searchIn(context, MI_MUSIC, name)) {
            return note + "دارم «$name» را از آهنگ‌های گوشی پخش می‌کنم"
        }
        val search = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(search)
            note + "دارم «$name» را پخش می‌کنم"
        } catch (e: ActivityNotFoundException) {
            note + youtube(context, name)
        }
    }

    private fun key(am: AudioManager, code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}

// ---------------- یادداشت صوتی ----------------

object NotesStore {
    private const val PREFS = "radin_notes"
    private const val KEY = "list"

    private val skip = setOf(
        "یادداشت", "یاداشت", "کن", "بنویس", "برام", "برایم", "لطفا", "لطفاً", "یه", "یک"
    )

    private val plural = Regex("یاد(د)?اشت ?(ها|هام|های|هامو|هایم)")

    fun isNoteCommand(t: String): Boolean = t.contains("یادداشت") || t.contains("یاداشت")

    fun load(context: Context): List<Pair<String, String>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]")
        val arr = JSONArray(raw ?: "[]")
        val out = mutableListOf<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Pair(o.optString("t"), o.optString("d")))
        }
        return out
    }

    private fun save(context: Context, list: List<Pair<String, String>>) {
        val arr = JSONArray()
        for (n in list) arr.put(JSONObject().put("t", n.first).put("d", n.second))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun remove(context: Context, index: Int) {
        val list = load(context).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            save(context, list)
        }
    }

    private fun stamp(): String {
        val now = java.util.Calendar.getInstance()
        val clock = String.format(
            Locale.US, "%02d:%02d",
            now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE)
        )
        return ShiftStore.titleOf(ShiftStore.today()) + " - " + toFaDigits(clock)
    }

    fun handle(context: Context, text: String, raw: String): String {
        val list = load(context)
        return when {
            plural.containsMatchIn(text) && (text.contains("پاک") || text.contains("حذف")) -> {
                save(context, emptyList())
                "همه‌ی یادداشت‌ها پاک شد"
            }
            plural.containsMatchIn(text) -> {
                context.startActivity(
                    Intent(context, NotesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                "یادداشت‌ها باز شد"
            }
            text.contains("آخرین") && (text.contains("پاک") || text.contains("حذف")) -> {
                if (list.isEmpty()) "یادداشتی نداری"
                else {
                    remove(context, list.size - 1)
                    "آخرین یادداشت پاک شد"
                }
            }
            text.contains("آخرین") -> {
                if (list.isEmpty()) "یادداشتی نداری"
                else "آخرین یادداشت: " + list.last().first
            }
            else -> {
                val words = raw.split(" ", "\u200c").filter { it.isNotBlank() && it !in skip }.toMutableList()
                if (words.firstOrNull() == "که") words.removeAt(0)
                val body = words.joinToString(" ").trim()
                if (body.isEmpty()) "چه چیزی را یادداشت کنم؟ بگو: «یادداشت کن ...»"
                else {
                    val updated = list.toMutableList()
                    updated.add(Pair(body, stamp()))
                    save(context, updated)
                    "یادداشت شد: $body"
                }
            }
        }
    }
}

class NotesActivity : AppCompatActivity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#040A2B")
        window.navigationBarColor = Color.parseColor("#0B1F66")
    }

    override fun onResume() {
        super.onResume()
        setContentView(buildUi())
    }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun buildUi(): View {
        val list = NotesStore.load(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(18), dp(14), dp(18))
        }
        box.addView(label("یادداشت‌ها", 24f, Color.parseColor("#EAF2FF")))
        if (list.isEmpty()) {
            box.addView(
                label("هنوز یادداشتی نداری. به رادین بگو: «یادداشت کن ...»", 13f, Color.parseColor("#8FB3FF")),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
            )
        }
        for (i in list.indices.reversed()) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#8C10246C"))
                    setStroke(dp(1), Color.parseColor("#5AAAFF"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            card.addView(label(list[i].first, 15f, Color.parseColor("#EAF2FF")))
            card.addView(label(list[i].second, 10f, Color.parseColor("#8FB3FF")))
            card.addView(label("حذف", 12f, Color.parseColor("#FF9C9C")).apply {
                gravity = Gravity.START
                setPadding(0, dp(6), 0, 0)
                setOnClickListener {
                    NotesStore.remove(this@NotesActivity, i)
                    setContentView(buildUi())
                }
            })
            box.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        return ScrollView(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#040A2B"), Color.parseColor("#0B1F66"))
            )
            addView(box)
        }
    }
}
