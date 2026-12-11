package com.radin.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.util.Locale
import org.vosk.android.RecognitionListener as VoskListener

class MainActivity : AppCompatActivity() {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var model: Model? = null
    private var offline: SpeechService? = null
    private lateinit var status: TextView
    private lateinit var result: TextView
    private lateinit var answer: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = label(18f, 0)
        status.text = "برای صحبت، دکمه را بزنید"
        result = label(18f, 48)
        answer = label(24f, 32)
        val onlineButton = Button(this).apply {
            text = "گوش بده"
            setOnClickListener { startListening() }
        }
        val offlineButton = Button(this).apply {
            text = "گوش بده (آفلاین)"
            setOnClickListener { startOffline() }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(onlineButton)
            addView(offlineButton)
            addView(result)
            addView(answer)
        }
        setContentView(layout)

        tts = TextToSpeech(this) { code ->
            if (code == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("fa"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA &&
                    r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }

        StorageService.unpack(this, "model-fa", "model",
            { loaded: Model -> model = loaded },
            { e -> status.text = "مدل آفلاین باز نشد: ${e.message}" })
    }

    private fun label(size: Float, top: Int) = TextView(this).apply {
        textSize = size
        gravity = Gravity.CENTER
        setPadding(0, top, 0, 0)
    }

    private fun hasMic(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.RECORD_AUDIO), 1
            )
        }
        return granted
    }

    private fun respond(heard: String) {
        status.text = "انجام شد"
        result.text = heard
        val reply = CommandHandler.handle(this, heard)
        answer.text = reply
        if (ttsReady) tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "radin")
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
        result.text = ""
        answer.text = ""
        recognizer?.startListening(intent)
    }

    private fun startOffline() {
        recognizer?.cancel()
        stopOffline()
        if (!hasMic()) return
        val m = model
        if (m == null) {
            status.text = "مدل آفلاین هنوز آماده نیست، کمی صبر کن"
            return
        }
        result.text = ""
        answer.text = ""
        try {
            val words = OfflineGrammar.build(this)
            offline = SpeechService(Recognizer(m, 16000f, words), 16000f)
            offline?.startListening(offlineListener, 8000)
            status.text = "آفلاین: در حال گوش دادن..."
        } catch (e: Exception) {
            status.text = "خطای آفلاین: ${e.message}"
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
        respond(text)
    }

    private val offlineListener = object : VoskListener {
        override fun onPartialResult(hypothesis: String?) {}
        override fun onResult(hypothesis: String?) = finishOffline(hypothesis)
        override fun onFinalResult(hypothesis: String?) = finishOffline(hypothesis)
        override fun onError(exception: Exception?) {
            stopOffline()
            status.text = "خطای آفلاین: ${exception?.message}"
        }
        override fun onTimeout() {
            stopOffline()
            status.text = "چیزی نشنیدم"
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            status.text = "در حال گوش دادن..."
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            status.text = "در حال پردازش..."
        }
        override fun onError(error: Int) {
            // خطاهای شبکه و سرور: خودکار برو سراغ آفلاین
            if (error == 1 || error == 2 || error == 4) startOffline()
            else status.text = "خطا در تشخیص گفتار (کد $error)"
        }
        override fun onResults(results: Bundle?) {
            val heard = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (heard == null) status.text = "چیزی تشخیص داده نشد"
            else respond(heard)
        }
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    override fun onDestroy() {
        stopOffline()
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
