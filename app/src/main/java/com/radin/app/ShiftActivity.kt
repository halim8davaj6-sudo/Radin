package com.radin.app

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.icu.util.Calendar
import android.icu.util.ULocale
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

object ShiftStore {
    val places = listOf("اورژانس ۱۱۵", "درمانگاه")
    val fill = intArrayOf(Color.rgb(245, 196, 179), Color.rgb(159, 225, 203))
    val ink = intArrayOf(Color.rgb(113, 43, 19), Color.rgb(8, 80, 65))
    val both = Color.rgb(250, 199, 117)
    val codes = listOf(
        listOf("DE", "N", "D", "E", "EN", "DN", "A", "B", "M", "F", "G", "م", "S"),
        listOf("ME", "M", "E", "N", "D", "H", "S", "EN", "NM")
    )
    val months = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun today(): Calendar = Calendar.getInstance(ULocale("fa_IR@calendar=persian"))

    fun key(c: Calendar) =
        "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"

    fun fa(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

    private fun prefs(context: Context) =
        context.getSharedPreferences("shifts", Context.MODE_PRIVATE)

    // خروجی: کد شیفت و همکارها
    fun get(context: Context, key: String, place: Int): Pair<String, String>? {
        val v = prefs(context).getString("$key#$place", null) ?: return null
        return v.substringBefore('\n') to v.substringAfter('\n', "")
    }

    fun save(context: Context, key: String, place: Int, code: String, with: String) {
        val editor = prefs(context).edit()
        if (code.isBlank()) editor.remove("$key#$place")
        else editor.putString("$key#$place", code.replace('\n', ' ') + "\n" + with)
        editor.apply()
    }

    fun next(context: Context, place: Int): String {
        val c = today()
        for (i in 1..90) {
            c.add(Calendar.DATE, 1)
            val s = get(context, key(c), place)
            if (s != null) {
                return fa(c.get(Calendar.DAY_OF_MONTH)) + " " +
                    months[c.get(Calendar.MONTH)] + "، " + s.first
            }
        }
        return "ثبت نشده"
    }
}

class ShiftActivity : AppCompatActivity() {
    private val month = ShiftStore.today().apply { set(Calendar.DAY_OF_MONTH, 1) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        draw()
    }

    private fun shape(color: Int, stroke: Boolean = false) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = 20f
        if (stroke) setStroke(4, Color.BLACK)
    }

    private fun text(value: String, size: Float = 16f, color: Int = Color.BLACK) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
        }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun row(views: List<View>) = LinearLayout(this).apply {
        views.forEach {
            addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(2, 2, 2, 2) })
        }
    }

    private fun move(step: Int) {
        month.add(Calendar.MONTH, step)
        draw()
    }

    private fun card(i: Int): View {
        val now = ShiftStore.get(this, ShiftStore.key(ShiftStore.today()), i)
        val ink = ShiftStore.ink[i]
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            background = shape(ShiftStore.fill[i])
            addView(text(ShiftStore.places[i], 15f, ink))
            addView(text("امروز: " + (now?.first ?: "ندارد"), 13f, ink))
            if (now != null && now.second.isNotBlank()) addView(text("با: " + now.second, 12f, ink))
            addView(text("بعدی: " + ShiftStore.next(this@ShiftActivity, i), 13f, ink))
        }
    }

    private fun draw() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(24, 48, 24, 48)
        }
        root.addView(text("شیفت‌ها", 20f))
        root.addView(row(listOf(card(0), card(1))))
        root.addView(row(listOf(
            button("ماه قبل") { move(-1) },
            text("${ShiftStore.months[month.get(Calendar.MONTH)]} " +
                ShiftStore.fa(month.get(Calendar.YEAR)), 16f),
            button("ماه بعد") { move(1) }
        )))
        val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        root.addView(row(names.mapIndexed { i, n ->
            text(n, 13f, if (i == 6) Color.RED else Color.DKGRAY)
        }))
        val offset = month.get(Calendar.DAY_OF_WEEK) % 7
        val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (week in 0 until 6) {
            root.addView(row((0 until 7).map { col ->
                val day = week * 7 + col - offset + 1
                if (day in 1..days) cell(day) else text("")
            }))
        }
        root.addView(text("رنگ ثابت هر محل: نارنجی ۱۱۵، سبزآبی درمانگاه، زرد هر دو", 12f, Color.DKGRAY))
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(root)
        })
    }

    private fun cell(day: Int): View {
        val key = "${month.get(Calendar.YEAR)}-${month.get(Calendar.MONTH) + 1}-$day"
        val a = ShiftStore.get(this, key, 0)
        val b = ShiftStore.get(this, key, 1)
        val color = when {
            a != null && b != null -> ShiftStore.both
            a != null -> ShiftStore.fill[0]
            b != null -> ShiftStore.fill[1]
            else -> Color.TRANSPARENT
        }
        val ink = when {
            a != null && b != null -> Color.rgb(99, 56, 6)
            a != null -> ShiftStore.ink[0]
            b != null -> ShiftStore.ink[1]
            else -> Color.BLACK
        }
        val label = listOfNotNull(a?.first, b?.first).joinToString("+")
        val isToday = key == ShiftStore.key(ShiftStore.today())
        return text(ShiftStore.fa(day) + "\n" + label, 12f, ink).apply {
            background = shape(color, isToday)
            setPadding(0, 12, 0, 12)
            setOnClickListener { edit(key, day) }
        }
    }

    private fun edit(key: String, day: Int) {
        var sel = 0
        val code = EditText(this).apply { hint = "کد شیفت" }
        val with = EditText(this).apply { hint = "اسم همکارها" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(24, 8, 24, 8)
        }
        fun load() {
            val old = ShiftStore.get(this, key, sel)
            code.setText(old?.first ?: "")
            with.setText(old?.second ?: "")
        }
        fun render() {
            box.removeAllViews()
            box.addView(row(ShiftStore.places.indices.map { i ->
                button((if (i == sel) "● " else "") + ShiftStore.places[i]) {
                    sel = i
                    load()
                    render()
                }
            }))
            ShiftStore.codes[sel].chunked(5).forEach { part ->
                box.addView(row(part.map { c -> button(c) { code.setText(c) } }))
            }
            box.addView(code)
            box.addView(with)
        }
        load()
        render()
        AlertDialog.Builder(this)
            .setTitle(ShiftStore.fa(day) + " " + ShiftStore.months[month.get(Calendar.MONTH)])
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                ShiftStore.save(this, key, sel,
                    code.text.toString().trim(), with.text.toString().trim())
                draw()
            }
            .setNeutralButton("حذف شیفت") { _, _ ->
                ShiftStore.save(this, key, sel, "", "")
                draw()
            }
            .setNegativeButton("لغو", null)
            .show()
    }
}
