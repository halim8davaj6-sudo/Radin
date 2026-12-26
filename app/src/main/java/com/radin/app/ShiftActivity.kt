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
import android.widget.ImageView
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
    val dayNames = arrayOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")

    fun today(): Calendar = Calendar.getInstance(ULocale("fa_IR@calendar=persian"))

    fun key(c: Calendar) =
        "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"

    fun fa(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

    fun faText(s: String): String = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    fun titleOf(c: Calendar): String =
        dayNames[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + fa(c.get(Calendar.DAY_OF_MONTH)) + " " +
            months[c.get(Calendar.MONTH)]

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

    fun describe(place: Int, code: String): String {
        val t = if (place == 0) when (code) {
            "DE" -> "07:30 تا 19:30 (12 ساعت)"
            "N" -> "19:30 تا 07:30 فردا (19 ساعت)"
            "D" -> "07:30 تا 13:30 (6 ساعت)"
            "E" -> "13:30 تا 19:30 (6 ساعت)"
            "EN" -> "13:30 تا 07:30 فردا (25 ساعت)"
            "DN" -> "07:30 تا 13:30 و 19:30 تا 07:30 فردا (25 ساعت)"
            "A", "B", "M", "F", "G" -> "شیفت 24 ساعته"
            "م" -> "مرخصی استحقاقی (7 ساعت)"
            "S" -> "مرخصی استعلاجی (7 ساعت)"
            else -> ""
        } else when (code) {
            "ME" -> "07:15 تا 20:00 (12:30 ساعت)"
            "M" -> "07:15 تا 14:30 (7:15 ساعت)"
            "E" -> "13:30 تا 20:00 (6:30 ساعت)"
            "N" -> "19:00 تا 08:00 فردا (12:30 ساعت)"
            "D" -> "کلینیک دیابت، 07:15 تا 14:30"
            "EN" -> "13:30 تا 08:00 فردا (18:30 ساعت)"
            "NM" -> "شب و صبح (19:15 ساعت)"
            "H" -> "مرخصی استحقاقی (7 ساعت)"
            "S" -> "مرخصی استعلاجی (7 ساعت)"
            else -> ""
        }
        return faText(t)
    }
}

class ShiftActivity : AppCompatActivity() {
    private val cText = Color.parseColor("#EAF2FF")
    private val cSub = Color.parseColor("#8FB3FF")
    private val cAccent = Color.parseColor("#27F0EA")
    private val red = Color.parseColor("#FF8A8A")
    private val teal = Color.parseColor("#5FE0BC")
    private var only = -1
    private var selected = ShiftStore.key(ShiftStore.today())
    private var selectedTitle = "امروز، " + ShiftStore.titleOf(ShiftStore.today())
    private val month = ShiftStore.today().apply { set(Calendar.DAY_OF_MONTH, 1) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#040A2B")
        window.navigationBarColor = Color.parseColor("#0B1F66")
        only = intent.getIntExtra("place", -1)
        draw()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: String, stroke: String, radius: Int = 14) = GradientDrawable().apply {
        setColor(Color.parseColor(fill))
        setStroke(dp(1), Color.parseColor(stroke))
        cornerRadius = dp(radius).toFloat()
    }

    private fun text(value: String, size: Float = 14f, color: Int = cText, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun row(views: List<View>) = LinearLayout(this).apply {
        views.forEach {
            addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) })
        }
    }

    private fun chipButton(label: String, action: () -> Unit) = text(label, 13f).apply {
        gravity = Gravity.CENTER
        background = shape("#8C10246C", "#5AAAFF", 12)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        setOnClickListener { action() }
    }

    private fun move(step: Int) {
        month.add(Calendar.MONTH, step)
        draw()
    }

    private fun draw() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(12), dp(12), dp(12), dp(16))
        }
        val title = when (only) {
            0 -> ShiftStore.places[0]
            1 -> ShiftStore.places[1]
            else -> "شیفت‌ها"
        }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(this@ShiftActivity).apply {
                setImageResource(R.drawable.ic_shifts)
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            addView(text(title, 22f, cText, true).apply { setPadding(dp(10), 0, 0, 0) })
        })
        root.addView(row(listOf(
            chipButton("ماه قبل") { move(-1) },
            text(ShiftStore.months[month.get(Calendar.MONTH)] + " " +
                ShiftStore.fa(month.get(Calendar.YEAR)), 16f, cText, true).apply { gravity = Gravity.CENTER },
            chipButton("ماه بعد") { move(1) }
        )), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        root.addView(row(names.mapIndexed { i, n ->
            text(n, 12f, if (i == 6) red else cSub).apply { gravity = Gravity.CENTER }
        }), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val offset = month.get(Calendar.DAY_OF_WEEK) % 7
        val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (week in 0 until 6) {
            root.addView(row((0 until 7).map { col ->
                val day = week * 7 + col - offset + 1
                if (day in 1..days) cell(day, col) else text("")
            }))
        }
        root.addView(details(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        root.addView(text("رنگ ثابت هر محل: قرمز ۱۱۵، سبزآبی درمانگاه", 11f, cSub).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#040A2B"), Color.parseColor("#08164F"), Color.parseColor("#0B1F66"))
            )
            addView(root)
        })
    }

    private fun cell(day: Int, col: Int): View {
        val key = "${month.get(Calendar.YEAR)}-${month.get(Calendar.MONTH) + 1}-$day"
        val a = if (only == 1) null else ShiftStore.get(this, key, 0)
        val b = if (only == 0) null else ShiftStore.get(this, key, 1)
        val isToday = key == ShiftStore.key(ShiftStore.today())
        val isSel = key == selected
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(5), 0, dp(5))
            background = when {
                isSel -> shape("#552F6BFF", "#27F0EA", 10)
                isToday -> shape("#22FFFFFF", "#8FB3FF", 10)
                else -> shape("#00000000", "#00000000", 10)
            }
            addView(text(ShiftStore.fa(day), 13f, if (col == 6) red else cText).apply { gravity = Gravity.CENTER })
            a?.let { addView(text(it.first, 9.5f, red, true).apply { gravity = Gravity.CENTER; maxLines = 1 }) }
            b?.let { addView(text(it.first, 9.5f, teal, true).apply { gravity = Gravity.CENTER; maxLines = 1 }) }
            minimumHeight = dp(52)
            setOnClickListener {
                selected = key
                selectedTitle = ShiftStore.dayNames[(col + 6) % 7] + " " + ShiftStore.fa(day) + " " +
                    ShiftStore.months[month.get(Calendar.MONTH)]
                draw()
            }
        }
        return box
    }

    private fun details(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape("#8C10246C", "#5AAAFF")
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        card.addView(text("جزئیات: $selectedTitle", 14f, cAccent, true))
        val list = if (only >= 0) listOf(only) else listOf(0, 1)
        for (p in list) {
            val s = ShiftStore.get(this, selected, p)
            val color = if (p == 0) red else teal
            card.addView(text(ShiftStore.places[p], 13f, color, true).apply { setPadding(0, dp(8), 0, 0) })
            if (s == null) {
                card.addView(text("شیفتی ثبت نشده", 12f, cSub))
            } else {
                card.addView(text("کد: " + s.first + (ShiftStore.describe(p, s.first).let { if (it.isEmpty()) "" else " — $it" }), 12.5f))
                if (s.second.isNotBlank()) card.addView(text("همکارها: " + s.second, 12f, cSub))
            }
        }
        card.addView(chipButton("ثبت / ویرایش شیفت این روز") { edit() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        return card
    }

    private fun edit() {
        var sel = if (only >= 0) only else 0
        val code = EditText(this).apply { hint = "کد شیفت" }
        val with = EditText(this).apply { hint = "اسم همکارها" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        fun load() {
            val old = ShiftStore.get(this, selected, sel)
            code.setText(old?.first ?: "")
            with.setText(old?.second ?: "")
        }
        fun render() {
            box.removeAllViews()
            if (only < 0) {
                box.addView(row(ShiftStore.places.indices.map { i ->
                    Button(this).apply {
                        text = (if (i == sel) "● " else "") + ShiftStore.places[i]
                        isAllCaps = false
                        setOnClickListener {
                            sel = i
                            load()
                            render()
                        }
                    }
                }))
            }
            ShiftStore.codes[sel].chunked(5).forEach { part ->
                box.addView(row(part.map { c ->
                    Button(this).apply {
                        text = c
                        isAllCaps = false
                        setOnClickListener { code.setText(c) }
                    }
                }))
            }
            box.addView(code)
            box.addView(with)
        }
        load()
        render()
        AlertDialog.Builder(this)
            .setTitle(selectedTitle)
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                ShiftStore.save(this, selected, sel, code.text.toString().trim(), with.text.toString().trim())
                draw()
            }
            .setNeutralButton("حذف شیفت") { _, _ ->
                ShiftStore.save(this, selected, sel, "", "")
                draw()
            }
            .setNegativeButton("لغو", null)
            .show()
    }
}
