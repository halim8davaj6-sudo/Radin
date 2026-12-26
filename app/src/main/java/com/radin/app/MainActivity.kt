package com.radin.app

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.icu.util.Calendar
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.vosk.android.RecognitionListener as VoskListener

class SquareFrame(context: android.content.Context) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(heightMeasureSpec, heightMeasureSpec)
    }
}

class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var model: Model? = null
    private var offline: SpeechService? = null
    private var torchOn = false
    private var state = "idle"
    private var ringAnim: ObjectAnimator? = null
    private var firstResume = true

    private lateinit var robot: ImageView
    private lateinit var ring: View
    private lateinit var bubbleTitle: TextView
    private lateinit var bubbleBody: TextView
    private lateinit var stateView: TextView
    private lateinit var chip: TextView
    private lateinit var input: EditText
    private lateinit var detailTitle: TextView
    private lateinit var detailRed: TextView
    private lateinit var detailTeal: TextView

    private val cText = Color.parseColor("#EAF2FF")
    private val cSub = Color.parseColor("#8FB3FF")
    private val cAccent = Color.parseColor("#27F0EA")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#040A2B")
        window.navigationBarColor = Color.parseColor("#0B1F66")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        setContentView(buildUi())

        tts = TextToSpeech(this) { code ->
            if (code == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("fa"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA &&
                    r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
        StorageService.unpack(this, "model-fa", "model",
            { loaded: Model -> model = loaded },
            { e -> stateView.text = "مدل آفلاین باز نشد: ${e.message}" })
        handler.postDelayed(blinkTask, 4200)
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) firstResume = false
        else setContentView(buildUi())
    }

    // ---------- ابزارهای ظاهر ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: String, stroke: String, radius: Int = 16) = GradientDrawable().apply {
        setColor(Color.parseColor(fill))
        setStroke(dp(1), Color.parseColor(stroke))
        cornerRadius = dp(radius).toFloat()
    }

    private fun label(value: String, size: Float, color: Int = cText, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun lp(weight: Float, top: Int = 0) =
        LinearLayout.LayoutParams(-1, 0, weight).apply { topMargin = top }

    private fun hint(title: String, body: String) {
        bubbleTitle.text = title
        bubbleBody.text = body
    }

    // ---------- ساخت صفحه ----------

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(12), dp(6), dp(12), dp(8))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#040A2B"),
                    Color.parseColor("#08164F"),
                    Color.parseColor("#0B1F66")
                )
            )
        }
        val gap = dp(6)
        root.addView(header(), lp(6.5f))
        root.addView(hero(), lp(18f, gap))
        root.addView(inputRow(), lp(5.5f, gap))
        root.addView(clockCard(), lp(17f, gap))
        root.addView(shiftCard(0), lp(8f, gap))
        root.addView(shiftCard(1), lp(8f, gap))
        root.addView(tiles(), lp(15f, gap))
        root.addView(nav(), lp(8.5f, gap))
        return root
    }

    private fun header(): View {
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

    private fun greeting(): String {
        val key = ShiftStore.key(ShiftStore.today())
        val a = ShiftStore.get(this, key, 0)?.first
        val b = ShiftStore.get(this, key, 1)?.first
        if (a == null && b == null) return "امروز شیفتی ثبت نشده."
        return "امروز: " + listOfNotNull(
            a?.let { "۱۱۵ $it" },
            b?.let { "درمانگاه $it" }
        ).joinToString(" و ")
    }

    private fun hero(): View {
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

    private fun inputRow(): View {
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

    private fun showDay(key: String, title: String) {
        detailTitle.text = title
        detailRed.text = dayLine(0, key)
        detailTeal.text = dayLine(1, key)
    }

    private fun dayLine(place: Int, key: String): String {
        val name = if (place == 0) "۱۱۵" else "درمانگاه"
        val s = ShiftStore.get(this, key, place) ?: return "$name: ندارد"
        val d = ShiftStore.describe(place, s.first)
        var line = "$name: ${s.first}" + (if (d.isEmpty()) "" else " — $d")
        if (s.second.isNotBlank()) line += " | همکار: ${s.second}"
        return line
    }

    private fun clockCard(): View {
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
                ShiftStore.get(this@MainActivity, key, 0)?.let {
                    addView(label(it.first, 9f, Color.parseColor("#FF8A8A"), true).apply {
                        gravity = Gravity.CENTER
                        maxLines = 1
                    })
                }
                ShiftStore.get(this@MainActivity, key, 1)?.let {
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

    private fun dot(color: String) = View(this).apply {
        background = GradientDrawable().apply {
            setShape(GradientDrawable.OVAL)
            setColor(Color.parseColor(color))
        }
        layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { setMargins(dp(1), 0, dp(1), 0) }
    }

    private fun shiftCard(place: Int): View {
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
            setOnClickListener { startActivity(Intent(this@MainActivity, ShiftActivity::class.java).putExtra("place", place)) }
        }
    }

    private fun tile(icon: Int, text: String, soon: Boolean, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (soon) alpha = 0.6f
            val img = ImageView(this@MainActivity).apply {
                setImageResource(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(4), dp(2), dp(4), dp(2))
            }
            addView(img, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(label(text, 10.5f).apply { gravity = Gravity.CENTER })
            setOnClickListener {
                if (soon) Toast.makeText(this@MainActivity, "این بخش به‌زودی اضافه می‌شود", Toast.LENGTH_SHORT).show()
                else action()
            }
        }

    private fun tiles(): View {
        fun row(vararg items: View) = LinearLayout(this).apply {
            items.forEach { addView(it, LinearLayout.LayoutParams(0, -1, 1f)) }
        }
        val r1 = row(
            tile(R.drawable.ic_alarm, "تایمر و آلارم", false) {
                hint("راهنما", "بگو: «تایمر پنج دقیقه» یا «آلارم ساعت هفت و نیم»")
            },
            tile(R.drawable.ic_call, "تماس", false) {
                hint("راهنما", "بگو: «به [اسم] زنگ بزن» یا «شماره‌ی ... را بگیر»")
            },
            tile(R.drawable.ic_flashlight, "چراغ‌قوه", false) { toggleTorch() },
            tile(R.drawable.ic_sound, "صدا و موسیقی", true) {}
        )
        val r2 = row(
            tile(R.drawable.ic_note, "یادداشت صوتی", true) {},
            tile(R.drawable.ic_sms, "پیامک", true) {},
            tile(R.drawable.ic_weather, "آب‌وهوا", true) {},
            tile(R.drawable.ic_prayer, "اوقات شرعی", true) {}
        )
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(r1, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(r2, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    private fun toggleTorch() {
        val reply = CommandHandler.handle(this, if (torchOn) "چراغ قوه خاموش کن" else "چراغ قوه روشن کن")
        if (reply.contains("روشن شد")) torchOn = true
        else if (reply.contains("خاموش شد")) torchOn = false
        hint("چراغ‌قوه", reply)
    }

    private fun nav(): View {
        fun item(icon: Int, text: String, active: Boolean, action: () -> Unit) =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(dp(8), dp(2), dp(8), 0)
                }, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(label(text, 10.5f, if (active) cAccent else cSub, active).apply {
                    gravity = Gravity.CENTER
                })
                setOnClickListener { action() }
            }
        val soon = { Toast.makeText(this, "این بخش به‌زودی اضافه می‌شود", Toast.LENGTH_SHORT).show() }
        return LinearLayout(this).apply {
            background = shape("#8C10246C", "#5AAAFF")
            setPadding(dp(4), dp(4), dp(4), dp(2))
            addView(item(R.drawable.ic_home, "خانه", true) {}, LinearLayout.LayoutParams(0, -1, 1f))
            addView(item(R.drawable.ic_shifts, "شیفت‌ها", false) {
                startActivity(Intent(this@MainActivity, ShiftActivity::class.java))
            }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(item(R.drawable.ic_reports, "گزارش‌ها", false) { soon() }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(item(R.drawable.ic_settings, "تنظیمات", false) { soon() }, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    // ---------- حالت‌های ربات ----------

    private val blinkTask = object : Runnable {
        override fun run() {
            if (state == "idle") {
                robot.setImageResource(R.drawable.radin_blink)
                handler.postDelayed({
                    if (state == "idle") robot.setImageResource(R.drawable.radin_idle)
                }, 150)
            }
            handler.postDelayed(this, 4200)
        }
    }

    private fun setState(s: String) {
        state = s
        when (s) {
            "listen" -> {
                robot.setImageResource(R.drawable.radin_listening)
                ringAnim?.cancel()
                ringAnim = ObjectAnimator.ofPropertyValuesHolder(
                    ring,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 0.95f, 1.06f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.95f, 1.06f)
                ).apply {
                    duration = 900
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                    start()
                }
            }
            "speak" -> {
                robot.setImageResource(R.drawable.radin_speaking)
                stopRing()
            }
            else -> {
                robot.setImageResource(R.drawable.radin_idle)
                stopRing()
            }
        }
    }

    private fun stopRing() {
        ringAnim?.cancel()
        ring.scaleX = 1f
        ring.scaleY = 1f
    }

    // ---------- دستور و جواب ----------

    private fun submitText() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        respond(t, "تایپی")
    }

    private fun respond(heard: String, mode: String) {
        chip.text = mode
        bubbleTitle.text = "شنیدم: $heard"
        val reply = CommandHandler.handle(this, heard)
        bubbleBody.text = reply
        stateView.text = "دارم جواب می‌دهم..."
        setState("speak")
        if (ttsReady) tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "radin")
        handler.postDelayed({
            if (state == "speak") {
                setState("idle")
                stateView.text = "برای صحبت، روی رادین بزن"
            }
        }, 3000)
    }

    // ---------- گوش دادن ----------

    private fun hasMic(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        return granted
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else if (requestCode == 1) {
            stateView.text = "بدون اجازه‌ی میکروفون نمی‌توانم گوش بدهم"
        }
    }

    private fun startListening() {
        stopOffline()
        if (!hasMic()) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            startOffline()
            return
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
        }
        recognizer?.startListening(intent)
    }

    private fun startOffline() {
        recognizer?.cancel()
        stopOffline()
        if (!hasMic()) return
        val m = model
        if (m == null) {
            stateView.text = "مدل آفلاین هنوز آماده نیست، کمی صبر کن"
            return
        }
        try {
            val words = OfflineGrammar.build(this)
            offline = SpeechService(Recognizer(m, 16000f, words), 16000f)
            offline?.startListening(offlineListener, 8000)
            setState("listen")
            stateView.text = "آفلاین: در حال گوش دادن..."
        } catch (e: Exception) {
            stateView.text = "خطای آفلاین: ${e.message}"
        }
    }

    private fun stopOffline() {
        offline?.stop()
        offline?.shutdown()
        offline = null
    }

    private fun finishOffline(json: String?) {
        val text = JSONObject(json ?: "{}").optString("text")
        if (text.isBlank()) return
        stopOffline()
        respond(text, "آفلاین")
    }

    private val offlineListener = object : VoskListener {
        override fun onPartialResult(hypothesis: String?) {}
        override fun onResult(hypothesis: String?) = finishOffline(hypothesis)
        override fun onFinalResult(hypothesis: String?) = finishOffline(hypothesis)
        override fun onError(exception: Exception?) {
            stopOffline()
            setState("idle")
            stateView.text = "خطای آفلاین: ${exception?.message}"
        }
        override fun onTimeout() {
            stopOffline()
            setState("idle")
            stateView.text = "چیزی نشنیدم"
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            setState("listen")
            stateView.text = "در حال گوش دادن..."
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            stateView.text = "در حال پردازش..."
        }
        override fun onError(error: Int) {
            // خطاهای شبکه و سرور: خودکار برو سراغ آفلاین
            if (error == 1 || error == 2 || error == 4) {
                startOffline()
            } else {
                setState("idle")
                stateView.text = if (error == 6 || error == 7) "چیزی نشنیدم" else "خطا در تشخیص گفتار (کد $error)"
            }
        }
        override fun onResults(results: Bundle?) {
            val heard = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (heard == null) {
                setState("idle")
                stateView.text = "چیزی تشخیص داده نشد"
            } else respond(heard, "آنلاین")
        }
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        ringAnim?.cancel()
        stopOffline()
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
