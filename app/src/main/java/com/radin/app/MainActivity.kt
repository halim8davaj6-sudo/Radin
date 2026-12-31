package com.radin.app

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : UiBase() {
    private val handler = Handler(Looper.getMainLooper())
    private var torchOn = false
    private var state = "idle"
    private var ringAnim: ObjectAnimator? = null
    private var firstResume = true
    private var conversation = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#040A2B")
        window.navigationBarColor = Color.parseColor("#0B1F66")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        setContentView(buildUi())
        initVoice()
        handler.postDelayed(blinkTask, 4200)
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) firstResume = false
        else setContentView(buildUi())
    }

    override fun status(text: String) {
        stateView.text = text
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
        robot.setOnClickListener { onAvatarTap() }
        root.addView(inputRow(), lp(5.5f, gap))
        root.addView(clockCard(), lp(17f, gap))
        root.addView(shiftCard(0), lp(8f, gap))
        root.addView(shiftCard(1), lp(8f, gap))
        root.addView(tiles(), lp(15f, gap))
        root.addView(nav(), lp(8.5f, gap))
        return root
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
            tile(R.drawable.ic_sound, "صدا و موسیقی", false) {
                hint("راهنما", "بگو: «آهنگ [اسم] را پخش کن»، «بعدی»، «قبلی»، «توقف»، «صدا بلندتر» یا «صدا روی پنجاه»")
            }
        )
        val r2 = row(
            tile(R.drawable.ic_note, "یادداشت صوتی", false) {
                startActivity(Intent(this@MainActivity, NotesActivity::class.java))
            },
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

    override fun setState(s: String) {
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

    // ---------- گفتگوی پیوسته ----------

    private fun onAvatarTap() {
        if (!conversation) {
            conversation = true
            stateView.text = "گفتگو روشن شد. برای پایان بگو «خداحافظ»"
            startListening()
        } else if (state == "idle") {
            startListening()
        } else {
            conversation = false
            tts?.stop()
            stopOffline()
            recognizer?.cancel()
            setState("idle")
            stateView.text = "گفتگو تمام شد. برای صحبت، روی رادین بزن"
        }
    }

    private fun afterSpeech() {
        if (state == "speak") {
            setState("idle")
            stateView.text = "برای صحبت، روی رادین بزن"
        }
        if (conversation) {
            handler.postDelayed({
                if (conversation && state == "idle") startListening()
            }, 500)
        }
    }

    // ---------- دستور و جواب ----------

    override fun submitText() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        respond(t, "تایپی")
    }

    override fun respond(heard: String, mode: String) {
        chip.text = mode
        bubbleTitle.text = "شنیدم: $heard"
        val bye = conversation && (heard.contains("خداحافظ") || heard.contains("خدا حافظ"))
        val reply = if (bye) "خداحافظ" else CommandHandler.handle(this, heard)
        if (bye) conversation = false
        bubbleBody.text = reply
        stateView.text = "دارم جواب می‌دهم..."
        setState("speak")
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    runOnUiThread { afterSpeech() }
                }
                override fun onError(utteranceId: String?) {
                    runOnUiThread { afterSpeech() }
                }
            })
            tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "radin")
        } else {
            handler.postDelayed({ afterSpeech() }, 3000)
        }
    }

    override fun onDestroy() {
        conversation = false
        handler.removeCallbacksAndMessages(null)
        ringAnim?.cancel()
        releaseVoice()
        super.onDestroy()
    }
}
