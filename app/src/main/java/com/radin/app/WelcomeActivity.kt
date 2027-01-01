package com.radin.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

class WelcomeActivity : VoiceBase() {
    private val handler = Handler(Looper.getMainLooper())
    private var state = "idle"
    private var conversation = false
    private var silentTries = 0
    private var frameError: String? = null

    private lateinit var avatar: AvatarView
    private lateinit var orb: OrbView
    private lateinit var stateText: TextView
    private lateinit var heardText: TextView
    private lateinit var replyText: TextView
    private lateinit var shiftText: TextView

    private val cText = Color.parseColor("#EAF2FF")
    private val cSub = Color.parseColor("#8FB3FF")
    private val cAccent = Color.parseColor("#27F0EA")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#040A2B")
        window.navigationBarColor = Color.parseColor("#0B1F66")
        setContentView(buildUi())
        frameError?.let { stateText.text = it }
        initVoice()
        handler.postDelayed(blinkTask, 3500)
    }

    override fun onResume() {
        super.onResume()
        shiftText.text = CommandHandler.handle(this, "امروز شیفت")
    }

    override fun onPause() {
        endConversation()
        super.onPause()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun loadFrames(): List<Bitmap> {
        return try {
            val sheet = assets.open("av_sheet.png").use { BitmapFactory.decodeStream(it) }
            val w = sheet.width / 2
            val h = sheet.height / 2
            listOf(
                Bitmap.createBitmap(sheet, 0, 0, w, h),
                Bitmap.createBitmap(sheet, w, 0, w, h),
                Bitmap.createBitmap(sheet, 0, h, w, h),
                Bitmap.createBitmap(sheet, w, h, w, h)
            )
        } catch (e: Exception) {
            frameError = "تصویر آواتار پیدا نشد: ${e.message}"
            List(4) { Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888) }
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun circle(size: Int, fill: String, stroke: String, text: String, sp: Float, action: () -> Unit) =
        TextView(this).apply {
            this.text = text
            textSize = sp
            setTextColor(cText)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.parseColor(fill))
                setStroke(dp(2), Color.parseColor(stroke))
            }
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply {
                setMargins(dp(14), 0, dp(14), 0)
            }
            setOnClickListener { action() }
        }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(28), dp(16), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#040A2B"),
                    Color.parseColor("#0A1150"),
                    Color.parseColor("#12206F")
                )
            )
        }
        root.addView(label("سلام! چطور کمکت کنم؟", 20f, cText, true))

        avatar = AvatarView(this, loadFrames())
        avatar.setOnClickListener { toggleConversation() }
        root.addView(avatar, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            setMargins(-dp(16), 0, -dp(16), 0)
        })

        stateText = label("برای صحبت، روی میکروفون بزن", 13f, cAccent)
        root.addView(stateText)

        heardText = label("", 13f, cSub)
        replyText = label("", 17f, cText).apply { maxLines = 4 }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#8C10246C"))
                setStroke(dp(1), Color.parseColor("#5AAAFF"))
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addView(heardText)
            addView(replyText)
        }
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        shiftText = label("", 12f, cSub).apply { setPadding(0, dp(10), 0, dp(6)) }
        root.addView(shiftText)

        orb = OrbView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(112), dp(112)).apply {
                setMargins(dp(8), 0, dp(8), 0)
            }
            setOnClickListener { toggleConversation() }
        }
        val row = LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            gravity = Gravity.CENTER
            addView(circle(56, "#10246C", "#5AAAFF", "خانه", 12f) {
                endConversation()
                startActivity(Intent(this@WelcomeActivity, MainActivity::class.java))
            })
            addView(orb)
            addView(circle(56, "#7A1F2B", "#FF6B6B", "✕", 20f) { endConversation() })
        }
        root.addView(row)
        return root
    }

    // ---------- حالت‌ها ----------

    override fun setState(s: String) {
        state = s
        avatar.mode = s
        orb.mode = s
    }

    override fun status(text: String) {
        stateText.text = text
        if (text.contains("پردازش")) {
            avatar.mode = "think"
            orb.mode = "think"
        }
    }

    private val blinkTask = object : Runnable {
        override fun run() {
            if (state != "speak") {
                avatar.blink = true
                handler.postDelayed({ avatar.blink = false }, 150)
            }
            handler.postDelayed(this, (3000 + Random.nextInt(2500)).toLong())
        }
    }

    // ---------- گفتگوی پیوسته ----------

    private fun toggleConversation() {
        if (!conversation) {
            conversation = true
            silentTries = 0
            stateText.text = "گفتگو روشن شد؛ برای پایان بگو «خداحافظ»"
            startListening()
        } else if (state == "idle") {
            silentTries = 0
            startListening()
        } else {
            endConversation()
        }
    }

    private fun endConversation() {
        conversation = false
        tts?.stop()
        stopOffline()
        recognizer?.cancel()
        setState("idle")
        stateText.text = "برای صحبت، روی میکروفون بزن"
    }

    // اگر در گفتگو چیزی نشنید، تا سه بار دوباره گوش می‌دهد
    override fun onListenEnded() {
        if (!conversation) return
        silentTries++
        if (silentTries >= 3) {
            endConversation()
            stateText.text = "چیزی نشنیدم؛ گفتگو تمام شد. برای ادامه روی میکروفون بزن"
        } else {
            handler.postDelayed({
                if (conversation && state == "idle") startListening()
            }, 600)
        }
    }

    private fun afterSpeech() {
        if (state == "speak") {
            setState("idle")
            stateText.text = "برای صحبت، روی میکروفون بزن"
        }
        if (conversation) {
            handler.postDelayed({
                if (conversation && state == "idle") startListening()
            }, 500)
        }
    }

    override fun respond(heard: String, mode: String) {
        silentTries = 0
        heardText.text = "شنیدم: $heard"
        val bye = conversation && (heard.contains("خداحافظ") || heard.contains("خدا حافظ"))
        val reply = if (bye) "خداحافظ" else CommandHandler.handle(this, heard)
        if (bye) conversation = false
        replyText.text = reply
        stateText.text = "دارم جواب می‌دهم..."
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
        releaseVoice()
        super.onDestroy()
    }
}
