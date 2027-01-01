package com.radin.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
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

abstract class VoiceBase : AppCompatActivity() {
    var recognizer: SpeechRecognizer? = null
    var tts: TextToSpeech? = null
    var ttsReady = false
    var model: Model? = null
    var offline: SpeechService? = null

    private val uiHandler = Handler(Looper.getMainLooper())
    private val mutedStreams = mutableListOf<Int>()
    private val unmuteTask = Runnable { unmuteBeep() }

    abstract fun respond(heard: String, mode: String)
    abstract fun setState(s: String)
    abstract fun status(text: String)

    // وقتی گوش دادن بدون شنیدن چیزی تمام شد صدا زده می‌شود
    open fun onListenEnded() {}

    // اگر درست باشد، وقتی گوگل زود قطع کرد بی‌صدا دوباره گوش می‌دهد
    open fun shouldRestartQuietly(): Boolean = false

    // ---------- بی‌صدا کردن بوق تشخیص گفتار ----------

    fun muteBeep() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        for (s in listOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)) {
            try {
                if (!am.isStreamMute(s)) {
                    am.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, 0)
                    if (s !in mutedStreams) mutedStreams.add(s)
                }
            } catch (e: Exception) {
            }
        }
        uiHandler.removeCallbacks(unmuteTask)
        uiHandler.postDelayed(unmuteTask, 20000)
    }

    fun unmuteBeep() {
        uiHandler.removeCallbacks(unmuteTask)
        if (mutedStreams.isEmpty()) return
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        for (s in mutedStreams) {
            try {
                am.adjustStreamVolume(s, AudioManager.ADJUST_UNMUTE, 0)
            } catch (e: Exception) {
            }
        }
        mutedStreams.clear()
    }

    fun unmuteBeepSoon() {
        uiHandler.postDelayed({ unmuteBeep() }, 600)
    }

    override fun onPause() {
        unmuteBeep()
        super.onPause()
    }

    // ---------- راه‌اندازی ----------

    fun initVoice() {
        tts = TextToSpeech(this) { code ->
            if (code == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("fa"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA &&
                    r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
        StorageService.unpack(this, "model-fa", "model",
            { loaded: Model -> model = loaded },
            { e -> status("مدل آفلاین باز نشد: ${e.message}") })
    }

    fun releaseVoice() {
        uiHandler.removeCallbacksAndMessages(null)
        unmuteBeep()
        stopOffline()
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }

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
            status("بدون اجازه‌ی میکروفون نمی‌توانم گوش بدهم")
        }
    }

    fun startListening() {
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
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4000L)
        }
        muteBeep()
        recognizer?.startListening(intent)
    }

    fun startOffline() {
        recognizer?.cancel()
        stopOffline()
        if (!hasMic()) return
        val m = model
        if (m == null) {
            status("مدل آفلاین هنوز آماده نیست، کمی صبر کن")
            return
        }
        try {
            val words = OfflineGrammar.build(this)
            offline = SpeechService(Recognizer(m, 16000f, words), 16000f)
            offline?.startListening(offlineListener, 10000)
            setState("listen")
            status("آفلاین: در حال گوش دادن...")
        } catch (e: Exception) {
            status("خطای آفلاین: ${e.message}")
        }
    }

    fun stopOffline() {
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
            status("خطای آفلاین: ${exception?.message}")
        }
        override fun onTimeout() {
            stopOffline()
            if (shouldRestartQuietly()) {
                uiHandler.postDelayed({ startOffline() }, 250)
                return
            }
            setState("idle")
            status("چیزی نشنیدم")
            onListenEnded()
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            setState("listen")
            status("در حال گوش دادن...")
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            status("در حال پردازش...")
        }
        override fun onError(error: Int) {
            // خطاهای شبکه و سرور: خودکار برو سراغ آفلاین
            if (error == 1 || error == 2 || error == 4) {
                unmuteBeep()
                startOffline()
                return
            }
            val silent = error == 6 || error == 7
            if ((silent || error == 8) && shouldRestartQuietly()) {
                uiHandler.postDelayed({ startListening() }, 300)
                return
            }
            unmuteBeep()
            setState("idle")
            status(if (silent) "چیزی نشنیدم" else "خطا در تشخیص گفتار (کد $error)")
            if (silent) onListenEnded()
        }
        override fun onResults(results: Bundle?) {
            val heard = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (heard == null) {
                if (shouldRestartQuietly()) {
                    uiHandler.postDelayed({ startListening() }, 300)
                    return
                }
                unmuteBeep()
                setState("idle")
                status("چیزی تشخیص داده نشد")
                onListenEnded()
            } else {
                unmuteBeep()
                respond(heard, "آنلاین")
            }
        }
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
