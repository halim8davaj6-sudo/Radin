package com.radin.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.icu.util.Calendar
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SquareFrame(context: Context) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(heightMeasureSpec, heightMeasureSpec)
    }
}

abstract class UiBase : VoiceBase() {
    lateinit var robot: ImageView
    lateinit var ring: View
    lateinit var bubbleTitle: TextView
    lateinit var bubbleBody: TextView
    lateinit var stateView: TextView
    lateinit var chip: TextView
    lateinit var input: EditText
    lateinit var detailTitle: TextView
    lateinit var detailRed: TextView
    lateinit var detailTeal: TextView

    val cText = Color.parseColor("#EAF2FF")
    val cSub = Color.parseColor("#8FB3FF")
    val cAccent = Color.parseColor("#27F0EA")

    abstract fun submitText()

    // ---------- ابزارهای ظاهر ----------

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun shape(fill: String, stroke: String, radius: Int = 16) = GradientDrawable().apply {
        setColor(Color.parseColor(fill))
        setStroke(dp(1), Color.parseColor(stroke))
        cornerRadius = dp(radius).toFloat()
    }

    fun label(value: String, size: Float, color: Int = cText, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun lp(weight: Float, top: Int = 0) =
        LinearLayout.LayoutParams(-1, 0, weight).apply { topMargin = top }

    fun hint(title: String, body: String) {
        bubbleTitle.text = title
        bubbleBody.text = body
    }

    // ---------- بخش‌های صفحه ----------

    fun header(): View {
        val c = ShiftStore.today()
        val days = arrayOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")
        val date = days[c.get(Calendar.DAY_OF_WEEK) - 1] + " " +
            ShiftStore.fa(c.get(Calendar.DAY_OF_MONTH)) + " " +
            ShiftStore.months[c.get(Calendar.MONTH)] + " " +
            ShiftStore.fa(c.get(Calendar.YEAR))
        val greg = SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(Date())
        chip = label("آماده", 10f, Color.parseColor("#0B5E49")).apply {
            background = shape("#CFF7EA", "#CFF7EA", 10)
            setPadding(dp(8), dp(1), dp(8), dp(1))
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label(date, 12f))
            addView(label(greg, 10f, cSub))
            addView(chip)
        }
        val title = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label("رادین", 24f, cText, true))
            addView(label("دستیار صوتی هوشمند شما", 10f, cSub))
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(info)
        }
    }

    fun greeting(): String {
        val key = ShiftStore.key(ShiftStore.today())
        val a = ShiftStore.get(this, key, 0)?.first
        val b = ShiftStore.get(this, key, 1)?.first
        if (a == null && b == null) return "امروز شیفتی ثبت نشده."
        return "امروز: " + listOfNotNull(
            a?.let { "۱۱۵ $it" },
            b?.let { "درمانگاه $it" }
        ).joinToString(" و ")
    }

    fun hero(): View {
        ring = View(this).apply {
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), Color.parseColor("#9927F0EA"))
            }
        }
        robot = ImageView(this).apply {
            setImageResource(R.drawable.radin_idle)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener { startListening() }
        }
        val robotBox = SquareFrame(this).apply {
            addView(ring, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
            addView(robot, FrameLayout.LayoutParams(-1, -1))
        }
        bubbleTitle = label("سلام!", 15f, cText, true)
        bubbleBody = label(greeting(), 12f, cSub)
        stateView = label("برای صحبت، روی رادین بزن", 10f, cAccent)
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape("#8C10246C", "#5AAAFF")
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(bubbleTitle)
            addView(bubbleBody)
            addView(stateView)
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(robotBox, LinearLayout.LayoutParams(-2, -1))
            addView(bubble, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
        }
    }

    fun inputRow(): View {
        input = EditText(this).apply {
            hint = "یا دستورت را اینجا تایپ کن"
            setHintTextColor(cSub)
            setTextColor(cText)
            textSize = 13f
            setSingleLine()
            background = null
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submitText()
                    true
                } else false
            }
        }
        val send = label("➤", 16f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            background = shape("#2F6BFF", "#2F6BFF", 10)
            setPadding(dp(14), 0, dp(14), 0)
            setOnClickListener { submitText() }
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = shape("#8C10246C", "#5AAAFF")
            setPadding(dp(10), 0, dp(6), 0)
            addView(input, LinearLayout.LayoutParams(0, -1, 1f))
            addView(send, LinearLayout.LayoutParams(-2, dp(34)))
        }
    }

    fun showDay(key: String, title: String) {
        detailTitle.text = title
        detailRed.text = dayLine(0, key)
        detailTeal.text = dayLine(1, key)
    }

    fun dayLine(place: Int, key: String): String {
        val name = if (place == 0) "۱۱۵" else "درمانگاه"
        val s = ShiftStore.get(this, key, place) ?: return "$name: ندارد"
        val d = ShiftStore.describe(place, s.first)
        var line = "$name: ${s.first}" + (if (d.isEmpty()) "" else " — $d")
        if (s.second.isNotBlank()) line += " | همکار: ${s.second}"
        return line
    }

    fun clockCard(): View {
        val clock = TextClock(this).apply {
            format12Hour = "HH:mm"
            format24Hour = "HH:mm"
            textSize = 24f
            setTextColor(cAccent)
            gravity = Gravity.CENTER
        }
        val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        val fullNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
        val todayKey = ShiftStore.key(ShiftStore.today())
        val c = ShiftStore.today()
        c.add(Calendar.DATE, -(c.get(Calendar.DAY_OF_WEEK) % 7))
        detailTitle = label("", 10.5f, cAccent, true)
        detailRed = label("", 10.5f, Color.parseColor("#FF9C9C")).apply { maxLines = 2 }
        detailTeal = label("", 10.5f, Color.parseColor("#7FE6C4")).apply { maxLines = 2 }
        val week = LinearLayout(this)
        for (i in 0..6) {
            val key = ShiftStore.key(c)
            val dayNum = c.get(Calendar.DAY_OF_MONTH)
            val title = (if (key == todayKey) "امروز، " else "") + fullNames[i] + " " +
                ShiftStore.fa(dayNum) + " " + ShiftStore.months[c.get(Calendar.MONTH)]
            val codes = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                ShiftStore.get(this@UiBase, key, 0)?.let {
                    addView(label(it.first, 9f, Color.parseColor("#FF8A8A"), true).apply {
                        gravity = Gravity.CENTER
                        maxLines = 1
                    })
                }
                ShiftStore.get(this@UiBase, key, 1)?.let {
                    addView(label(it.first, 9f, Color.parseColor("#5FE0BC"), true).apply {
                        gravity = Gravity.CENTER
                        maxLines = 1
                    })
                }
            }
            val num = label(ShiftStore.fa(dayNum), 13f).apply {
                gravity = Gravity.CENTER
                if (key == todayKey) background = shape("#2F6BFF", "#2F6BFF", 9)
                setPadding(0, dp(3), 0, dp(3))
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                addView(label(names[i], 10f, if (i == 6) Color.parseColor("#FF8A8A") else cSub))
                addView(num, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                addView(codes, LinearLayout.LayoutParams(-1, -2))
                setOnClickListener { showDay(key, title) }
            }
            week.addView(col, LinearLayout.LayoutParams(0, -1, 1f))
            c.add(Calendar.DATE, 1)
        }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(clock, LinearLayout.LayoutParams(dp(84), -2))
            addView(week, LinearLayout.LayoutParams(0, -1, 1f))
        }
        val detail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(2), dp(4), 0)
            addView(detailTitle)
            addView(detailRed)
            addView(detailTeal)
        }
        showDay(todayKey, "امروز، " + ShiftStore.titleOf(ShiftStore.today()))
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape("#8C10246C", "#5AAAFF")
            setPadding(dp(10), dp(4), dp(10), dp(6))
            addView(top, LinearLayout.LayoutParams(-1, 0, 1.5f))
            addView(detail, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    fun shiftCard(place: Int): View {
        val key = ShiftStore.key(ShiftStore.today())
        val now = ShiftStore.get(this, key, place)?.first ?: "ندارد"
        val next = ShiftStore.next(this, place)
        val fill = if (place == 0) "#99781932" else "#990A5A50"
        val stroke = if (place == 0) "#FF6B6B" else "#2FD3A5"
        val ink = Color.parseColor(if (place == 0) "#FFB4B4" else "#9FE1CB")
        val name = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(label(if (place == 0) "۱۱۵" else "✚", 18f, cText, true))
            addView(label(if (place == 0) "اورژانس" else "درمانگاه", 11f))
        }
        fun col(title: String, value: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
            addView(label(title, 9.5f, ink))
            addView(label(value, 13f))
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = shape(fill, stroke)
            setPadding(dp(10), 0, dp(10), 0)
            addView(name, LinearLayout.LayoutParams(dp(62), -2))
            addView(col("شیفت امروز", now), LinearLayout.LayoutParams(0, -2, 1f))
            addView(col("شیفت بعدی", next), LinearLayout.LayoutParams(0, -2, 1.3f))
            setOnClickListener {
                startActivity(Intent(this@UiBase, ShiftActivity::class.java).putExtra("place", place))
            }
        }
    }

    fun tile(icon: Int, text: String, soon: Boolean, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (soon) alpha = 0.6f
            val img = ImageView(this@UiBase).apply {
                setImageResource(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(4), dp(2), dp(4), dp(2))
            }
            addView(img, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(label(text, 10.5f).apply { gravity = Gravity.CENTER })
            setOnClickListener {
                if (soon) Toast.makeText(this@UiBase, "این بخش به‌زودی اضافه می‌شود", Toast.LENGTH_SHORT).show()
                else action()
            }
        }
}
